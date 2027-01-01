package com.weddingapp;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Keeps cookies between calls, and sends the CSRF token as the frontend does. Each one is another device. */
public class TestBrowser {

	private final RestTestClient client;
	private final String userAgent;
	private final Map<String, ResponseCookie> cookies = new LinkedHashMap<>();

	public TestBrowser(RestTestClient client) {
		this(client, "Test");
	}

	/** @param userAgent how it introduces itself to the server */
	public TestBrowser(RestTestClient client, String userAgent) {
		this.client = client;
		this.userAgent = userAgent;
	}

	/** @param json is empty when the answer has no content */
	public record Answer(int status, JsonNode json) {

		public String code() {
			return json.path("code").asString();
		}
	}

	public Answer get(String uri) {
		return keepCookies(prepare(client.get().uri(uri)).exchange());
	}

	/** @return the content of a file. Fails unless the answer is 200 */
	public byte[] download(String uri) {
		return prepare(client.get().uri(uri)).exchange().expectStatus().isOk().expectBody().returnResult()
			.getResponseBodyContent();
	}

	public Answer post(String uri, String json) {
		return change(() -> prepare(client.post().uri(uri)).contentType(MediaType.APPLICATION_JSON).body(json).exchange());
	}

	public Answer put(String uri, String json) {
		return change(() -> prepare(client.put().uri(uri)).contentType(MediaType.APPLICATION_JSON).body(json).exchange());
	}

	public Answer patch(String uri, String json) {
		return change(() -> prepare(client.patch().uri(uri)).contentType(MediaType.APPLICATION_JSON).body(json).exchange());
	}

	public Answer delete(String uri) {
		return change(() -> prepare(client.delete().uri(uri)).exchange());
	}

	public ResponseCookie cookie(String name) {
		return cookies.get(name);
	}

	public void setCookie(ResponseCookie cookie) {
		cookies.put(cookie.getName(), cookie);
	}

	/** The first refusal brings a new token, and the frontend tries again with that. */
	private Answer change(Supplier<RestTestClient.ResponseSpec> call) {
		Answer answer = keepCookies(call.get());
		return answer.code().equals("CSRF_INVALID") ? keepCookies(call.get()) : answer;
	}

	private <S extends RestTestClient.RequestHeadersSpec<?>> S prepare(S request) {
		ResponseCookie token = cookies.get("XSRF-TOKEN");
		request.cookies(all -> cookies.forEach((name, cookie) -> all.add(name, cookie.getValue())))
			.header("User-Agent", userAgent)
			.header("X-XSRF-TOKEN", token == null ? "none" : token.getValue());
		return request;
	}

	private Answer keepCookies(RestTestClient.ResponseSpec response) {
		EntityExchangeResult<byte[]> result = response.expectBody().returnResult();
		result.getResponseCookies().values().forEach(sent -> sent.forEach(cookie -> {
			if (cookie.getMaxAge().isZero()) {
				cookies.remove(cookie.getName());
			} else {
				cookies.put(cookie.getName(), cookie);
			}
		}));
		byte[] body = result.getResponseBodyContent();
		return new Answer(result.getStatus().value(),
				JsonMapper.shared().readTree(body == null || body.length == 0 ? "{}".getBytes() : body));
	}
}
