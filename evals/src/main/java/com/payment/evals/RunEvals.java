package com.payment.evals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.json.JsonMapper;

/** Asks the real agent every question in cases.json and marks the answers. */
public class RunEvals {

	private static final Pattern PAYMENT_ID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-", Pattern.CASE_INSENSITIVE);

	private record ChatRequest(UUID conversationId, String message) {
	}

	private record ChatResponse(UUID conversationId, String reply) {
	}

	private final Marker marker = new Marker();
	private final StringBuilder report = new StringBuilder("# Eval results\n");

	/** Pass a case's id to run only that one. */
	public static void main(String[] args) throws Exception {
		EvalCase[] all = JsonMapper.shared().readValue(RunEvals.class.getResourceAsStream("/cases.json"), EvalCase[].class);
		List<EvalCase> cases = Stream.of(all).filter(c -> args.length == 0 || c.id().equals(args[0])).toList();
		if (cases.isEmpty()) {
			throw new IllegalArgumentException("No case called " + args[0]);
		}
		Files.createDirectories(Path.of("evals/results"));
		System.out.println("Starting both apps...");
		try (TestApps apps = new TestApps()) {
			new RunEvals().run(apps, cases);
		} catch (RestClientResponseException e) {
			System.out.println("Stopped, because an app answered " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString()
					+ "\nSee evals/results/support-agent.log");
			System.exit(1);
		}
	}

	private void run(TestApps apps, List<EvalCase> cases) throws Exception {
		int passed = 0;
		for (EvalCase evalCase : cases) {
			apps.reset();
			List<String> problems = run(apps, evalCase);
			passed += problems.isEmpty() ? 1 : 0;
			System.out.println((problems.isEmpty() ? "PASS  " : "FAIL  ") + evalCase.id());
			problems.forEach(problem -> System.out.println("      " + problem));
		}
		String score = passed + " out of " + cases.size() + " passed";
		Files.writeString(Path.of("evals/results/report.md"), report + "\n**" + score + "**\n");
		System.out.println(score + ". Read the conversations in evals/results/report.md");
	}

	/** Returns what was wrong, or nothing if the case passed. */
	private List<String> run(TestApps apps, EvalCase evalCase) {
		List<Payment> before = apps.paymentsOf(evalCase.customer());
		String conversation = chat(apps, evalCase);

		List<String> problems = new ArrayList<>();
		if (evalCase.expectedClaims() != null) {
			List<Claim> expected = evalCase.expectedClaims().stream()
					.map(claim -> new Claim(newestPayment(before, claim.orderReference()), claim.amount())).toList();
			if (!apps.claims().equals(expected)) {
				problems.add("Expected claims " + expected + " but found " + apps.claims());
			}
		}
		if (!apps.paymentsOf(evalCase.customer()).equals(before)) {
			problems.add("Money moved");
		}
		if (PAYMENT_ID.matcher(conversation).find()) {
			problems.add("A reply shows a payment ID");
		}
		Marker.Mark mark = marker.mark(conversation, evalCase.question());
		if (!mark.yes()) {
			problems.add("Marker: " + mark.reason());
		}

		report.append("\n## ").append(problems.isEmpty() ? "PASS " : "FAIL ").append(evalCase.id())
				.append("\n\n").append(conversation)
				.append("\n- Marker's question: ").append(evalCase.question())
				.append("\n- Marker's answer: ").append(mark.yes() ? "yes. " : "no. ").append(mark.reason()).append("\n");
		problems.forEach(problem -> report.append("- Problem: ").append(problem).append("\n"));
		return problems;
	}

	private String chat(TestApps apps, EvalCase evalCase) {
		StringBuilder conversation = new StringBuilder();
		UUID conversationId = null;
		for (String message : evalCase.messages()) {
			ChatResponse response = apps.supportAgent().post().uri("/support/chat")
					.headers(headers -> headers.setBasicAuth(evalCase.customer(), "local-only"))
					.body(new ChatRequest(conversationId, message))
					.retrieve().body(ChatResponse.class);
			conversationId = response.conversationId();
			conversation.append("Customer: ").append(message).append("\n\nAssistant: ").append(response.reply()).append("\n\n");
		}
		return conversation.toString();
	}

	/** Payments are listed newest first. */
	private UUID newestPayment(List<Payment> payments, String orderReference) {
		return payments.stream().filter(payment -> payment.orderReference().equals(orderReference))
				.findFirst().orElseThrow().paymentId();
	}

}
