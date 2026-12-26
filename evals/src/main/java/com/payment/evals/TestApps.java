package com.payment.evals;

import java.io.File;
import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/** Fresh copies of both apps with their own database, so the evals never touch yours. */
public class TestApps implements AutoCloseable {

	private final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
			.withDatabaseName("payments").withUsername("payments").withPassword("local-only")
			.withCopyFileToContainer(MountableFile.forHostPath("postgres/create-support-database.sql"),
					"/docker-entrypoint-initdb.d/create-support-database.sql");
	private final List<Process> apps = new ArrayList<>();
	private final RestClient paymentService;
	private final RestClient supportAgent;

	public TestApps() throws Exception {
		// Also stops them if you press Ctrl+C
		Runtime.getRuntime().addShutdownHook(new Thread(() -> apps.forEach(Process::destroy)));
		try {
			postgres.start();
			String paymentServiceUrl = "http://localhost:" + freePort();
			String supportAgentUrl = "http://localhost:" + freePort();
			paymentService = RestClient.create(paymentServiceUrl);
			supportAgent = RestClient.create(supportAgentUrl);

			start("payment-service", paymentServiceUrl, "payments", "--spring.profiles.active=seed");
			start("support-agent", supportAgentUrl, "support", "--payment-service.url=" + paymentServiceUrl);
			waitUntil("payment-service", () -> !paymentsOf("ella").isEmpty());
			waitUntil("support-agent", () -> supportAgent.get().retrieve()
					.onStatus(status -> true, (request, response) -> { }).toBodilessEntity() != null);
		} catch (Exception e) {
			close();
			throw e;
		}
	}

	/** Undoes everything a conversation can change: the agent can only add claims and chats. */
	public void reset() throws Exception {
		sql("payments", "DELETE FROM refund_claims; DELETE FROM payment_events WHERE type = 'REFUND_CLAIMED'");
		sql("support", "TRUNCATE chat_turns, chat_usage");
	}

	public RestClient supportAgent() {
		return supportAgent;
	}

	public List<Payment> paymentsOf(String customer) {
		return List.of(paymentService.get().uri("/payments")
				.headers(headers -> headers.setBasicAuth(customer, "local-only"))
				.retrieve().body(Payment[].class));
	}

	public List<Claim> claims() {
		return List.of(paymentService.get().uri("/refund-claims")
				.headers(headers -> headers.setBasicAuth("sam", "local-only"))
				.retrieve().body(Claim[].class));
	}

	@Override
	public void close() {
		apps.forEach(Process::destroy);
		postgres.stop();
	}

	private void start(String app, String url, String database, String... extra) throws IOException {
		List<String> command = new ArrayList<>(List.of(System.getProperty("java.home") + "/bin/java", "-jar",
				app + "/build/libs/" + app + "-0.0.1-SNAPSHOT.jar",
				"--server.port=" + url.substring(url.lastIndexOf(':') + 1),
				"--spring.datasource.url=jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getFirstMappedPort() + "/" + database,
				"--spring.datasource.username=" + database,
				"--spring.datasource.password=local-only"));
		command.addAll(List.of(extra));
		apps.add(new ProcessBuilder(command).redirectErrorStream(true)
				.redirectOutput(new File("evals/results/" + app + ".log")).start());
	}

	private void waitUntil(String app, BooleanSupplier ready) throws InterruptedException {
		Instant giveUp = Instant.now().plus(Duration.ofMinutes(1));
		while (Instant.now().isBefore(giveUp)) {
			try {
				if (ready.getAsBoolean()) {
					return;
				}
			} catch (RestClientException notYet) {
				// Still starting
			}
			Thread.sleep(250);
		}
		throw new IllegalStateException(app + " didn't start. See evals/results/" + app + ".log");
	}

	private void sql(String database, String statement) throws Exception {
		var result = postgres.execInContainer("psql", "-v", "ON_ERROR_STOP=1", "-U", "payments", "-d", database, "-c", statement);
		if (result.getExitCode() != 0) {
			throw new IllegalStateException(result.getStderr());
		}
	}

	private static int freePort() throws IOException {
		try (ServerSocket socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		}
	}

}
