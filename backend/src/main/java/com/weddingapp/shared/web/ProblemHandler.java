package com.weddingapp.shared.web;

import com.weddingapp.shared.DomainException;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DatabindException;

/**
 * Turns every exception into {@code application/problem+json} with a stable {@code code}.
 *
 * <p>Business rules supply their own code. Any other error uses the name of its HTTP status, such as
 * {@code NOT_FOUND}.
 */
@RestControllerAdvice
class ProblemHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ProblemHandler.class);

	private final AuthenticationTrustResolver trust = new AuthenticationTrustResolverImpl();

	/** One rejected input. {@code field} is null when the rule covers the whole request. */
	record InputError(@Nullable String field, String code) {
	}

	@ExceptionHandler
	ResponseEntity<Object> handle(DomainException ex, WebRequest request) {
		HttpStatus status = switch (ex.kind()) {
			case INVALID -> HttpStatus.UNPROCESSABLE_CONTENT;
			case FORBIDDEN -> HttpStatus.FORBIDDEN;
			case NOT_FOUND -> HttpStatus.NOT_FOUND;
			case CONFLICT -> HttpStatus.CONFLICT;
			case TOO_MANY -> HttpStatus.TOO_MANY_REQUESTS;
			case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
		};
		ProblemDetail problem = ProblemDetail.forStatus(status);
		ex.properties().forEach(problem::setProperty);
		problem.setProperty("code", ex.code());
		return createResponseEntity(problem, new HttpHeaders(), status, request);
	}

	@ExceptionHandler
	ResponseEntity<Object> handle(AuthenticationException ex, WebRequest request) {
		return respond(ex, HttpStatus.UNAUTHORIZED, request);
	}

	@ExceptionHandler
	ResponseEntity<Object> handle(AccessDeniedException ex, WebRequest request) {
		if (ex instanceof CsrfException) {
			ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.FORBIDDEN);
			problem.setProperty("code", "CSRF_INVALID");
			return handleExceptionInternal(ex, problem, new HttpHeaders(), HttpStatus.FORBIDDEN, request);
		}
		boolean loggedIn = trust.isAuthenticated(SecurityContextHolder.getContext().getAuthentication());
		return respond(ex, loggedIn ? HttpStatus.FORBIDDEN : HttpStatus.UNAUTHORIZED, request);
	}

	@ExceptionHandler
	ResponseEntity<Object> handle(Exception ex, WebRequest request) {
		return respond(ex, HttpStatus.INTERNAL_SERVER_ERROR, request);
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return invalid(ex, ex.getAllErrors().stream().map(ProblemHandler::inputError), headers, request);
	}

	/** The body is JSON, but one value does not fit its type, such as a phone number that does not exist. */
	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		if (ex.getCause() instanceof DatabindException cause && !cause.getPath().isEmpty()) {
			return invalid(ex, Stream.of(new InputError(field(cause), "INVALID")), headers, request);
		}
		return super.handleHttpMessageNotReadable(ex, headers, status, request);
	}

	/** The same code as when {@code media} refuses a file, because it means the same to the person. */
	@Override
	protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail problem = ProblemDetail.forStatus(status);
		problem.setProperty("code", "FILE_TOO_LARGE");
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		if (ex.isForReturnValue()) {
			return respond(ex, HttpStatus.INTERNAL_SERVER_ERROR, request);
		}
		return invalid(ex, ex.getParameterValidationResults().stream().flatMap(ProblemHandler::inputErrors), headers,
				request);
	}

	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		if (status.is5xxServerError()) {
			log.error("Request failed", ex);
		}
		return super.handleExceptionInternal(ex, body, headers, status, request);
	}

	@Override
	protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers, HttpStatusCode status,
			WebRequest request) {
		if (body instanceof ProblemDetail problem) {
			Problems.addDefaultCode(problem);
		}
		return super.createResponseEntity(body, headers, status, request);
	}

	private ResponseEntity<Object> respond(Exception ex, HttpStatus status, WebRequest request) {
		return handleExceptionInternal(ex, ProblemDetail.forStatus(status), new HttpHeaders(), status, request);
	}

	private ResponseEntity<Object> invalid(Exception ex, Stream<InputError> errors, HttpHeaders headers,
			WebRequest request) {
		List<InputError> found = errors.toList();
		ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
		problem.setProperty("code", "VALIDATION_FAILED");
		problem.setProperty("errors", found);
		return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
	}

	private static Stream<InputError> inputErrors(ParameterValidationResult result) {
		if (result instanceof ParameterErrors errors) {
			return errors.getAllErrors().stream().map(ProblemHandler::inputError);
		}
		String parameter = result.getMethodParameter().getParameterName();
		return result.getResolvableErrors().stream().map(error -> new InputError(parameter, constraint(error)));
	}

	/** Written as Spring does for its own checks: {@code prices[1].amount}. */
	private static String field(DatabindException ex) {
		StringBuilder field = new StringBuilder();
		for (JacksonException.Reference step : ex.getPath()) {
			if (step.getPropertyName() == null) {
				field.append('[').append(step.getIndex()).append(']');
			} else {
				field.append(field.isEmpty() ? "" : ".").append(step.getPropertyName());
			}
		}
		return field.toString();
	}

	private static InputError inputError(ObjectError error) {
		return new InputError(error instanceof FieldError field ? field.getField() : null, constraint(error));
	}

	/** Spring lists codes from most to least specific, so the last is the plain name: NotBlank gives NOT_BLANK. */
	private static String constraint(MessageSourceResolvable error) {
		String[] codes = error.getCodes();
		if (codes == null || codes.length == 0) {
			return "INVALID";
		}
		return codes[codes.length - 1].replaceAll("([a-z0-9])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT);
	}
}
