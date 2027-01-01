package com.weddingapp.accounts.infrastructure;

import com.weddingapp.accounts.application.ManageAdministrators;
import com.weddingapp.shared.DomainException;
import com.weddingapp.shared.PhoneNumber;
import java.util.List;
import java.util.Map;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.stereotype.Component;

/**
 * Gives and takes the role of an administrator (ACC-16), for somebody who can start programs on the server:
 * {@code --administrator=add --phone="077 123 4567" --reason="Runs the website"}. Does nothing in a normal start.
 *
 * <p>It prints and does not log, because the key for the app must not end up in a log file.
 */
@Component
class AdministratorCommand implements ApplicationRunner, ExitCodeGenerator {

	private static final String HELP = """
			Use --administrator=add, --administrator=new-key or --administrator=remove,
			each with --phone="077 123 4567" and --reason="Why you do this".""";

	private static final Map<String, String> REFUSALS = Map.of(
			"NOT_FOUND", "No account has this phone number. Sign up on the website first.",
			"ALREADY_ADMINISTRATOR", "This account is an administrator already. For a new key, use --administrator=new-key.",
			"NOT_AN_ADMINISTRATOR", "This account is not an administrator.",
			"ACCOUNT_IS_BEING_DELETED", "This account will be deleted. Its owner has to choose \"Keep my account\" first.");

	private final ManageAdministrators administrators;
	private int exitCode;

	AdministratorCommand(ManageAdministrators administrators) {
		this.administrators = administrators;
	}

	@Override
	public void run(ApplicationArguments arguments) {
		if (!arguments.containsOption("administrator")) {
			return;
		}
		try {
			print(done(value(arguments, "administrator"), phone(arguments), value(arguments, "reason")));
			exitCode = 0;
		} catch (DomainException ex) {
			fail(REFUSALS.getOrDefault(ex.code(), ex.code()));
		} catch (IllegalArgumentException ex) {
			fail(ex.getMessage());
		}
	}

	@Override
	public int getExitCode() {
		return exitCode;
	}

	private String done(String command, PhoneNumber phone, String reason) {
		return switch (command) {
			case "add" -> "This account is an administrator now.\n" + showKey(administrators.add(phone, reason));
			case "new-key" -> "The old key does not work any more.\n"
					+ showKey(administrators.replaceSecondFactor(phone, reason));
			case "remove" -> {
				administrators.remove(phone, reason);
				yield "This account is not an administrator any more.";
			}
			default -> throw new IllegalArgumentException(HELP);
		};
	}

	private static String showKey(String key) {
		return """

				Key for the authenticator app:  %s

				Add it to an app such as Google Authenticator: choose "Enter a setup key", and "Time based".
				Nobody can show this key again. Then log in on the website and open "Administration".""".formatted(key);
	}

	private static PhoneNumber phone(ApplicationArguments arguments) {
		String typed = value(arguments, "phone");
		try {
			return PhoneNumber.parse(typed);
		} catch (IllegalArgumentException ex) {
			throw new IllegalArgumentException("No such phone number exists.\n" + HELP);
		}
	}

	private static String value(ApplicationArguments arguments, String name) {
		List<String> values = arguments.getOptionValues(name);
		if (values == null || values.size() != 1 || values.getFirst().isBlank()) {
			throw new IllegalArgumentException("--" + name + " is missing.\n" + HELP);
		}
		return values.getFirst();
	}

	private void fail(String reason) {
		print("Nothing was changed. " + reason);
		exitCode = 1;
	}

	private static void print(String text) {
		System.out.println("\n" + text + "\n");
	}
}
