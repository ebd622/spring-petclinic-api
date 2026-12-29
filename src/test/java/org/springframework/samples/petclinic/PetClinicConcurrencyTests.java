package org.springframework.samples.petclinic;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.samples.petclinic.owner.Owner;
import org.springframework.samples.petclinic.owner.OwnerRepository;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = { "petclinic.api.enabled=true", "petclinic.api.browser-origin=https://clinic.example" })
public class PetClinicConcurrencyTests {

	@LocalServerPort
	private int port;

	@Autowired
	private OwnerRepository ownerRepository;

	@Test
	void blocksCaseVariantDuplicateAcrossMvcAndApi() throws Exception {
		int ownerId = 2;
		String petName = "MixedChannelPet";
		RestClient client = RestClient.builder().baseUrl("http://localhost:" + this.port).build();
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("name", petName);
		form.add("birthDate", "2020-01-01");
		form.add("type", "cat");
		var ready = new CountDownLatch(2);
		var start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(2);
		try {
			var mvc = executor.submit(() -> {
				ready.countDown();
				assertThat(start.await(10, TimeUnit.SECONDS)).isTrue();
				return client.post()
					.uri("/owners/{ownerId}/pets/new", ownerId)
					.contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.body(form)
					.exchange((request, response) -> ResponseEntity.status(response.getStatusCode())
						.headers(response.getHeaders())
						.body(response.bodyTo(String.class)));
			});
			var api = executor.submit(() -> {
				ready.countDown();
				assertThat(start.await(10, TimeUnit.SECONDS)).isTrue();
				return client.post()
					.uri("/api/v1/owners/{ownerId}/pets", ownerId)
					.contentType(MediaType.APPLICATION_JSON)
					.body("""
							{"name":"MIXEDCHANNELPET","birthDate":"2020-01-01","typeId":1}
							""")
					.exchange((request, response) -> response.getStatusCode());
			});
			assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
			start.countDown();
			var mvcResult = mvc.get(10, TimeUnit.SECONDS);
			var apiStatus = api.get(10, TimeUnit.SECONDS);
			if (apiStatus == HttpStatus.CREATED) {
				assertThat(mvcResult.getStatusCode()).isEqualTo(HttpStatus.OK);
				assertThat(mvcResult.getBody()).contains("is already in use");
			}
			else {
				assertThat(apiStatus).isEqualTo(HttpStatus.CONFLICT);
				assertThat(mvcResult.getStatusCode()).isEqualTo(HttpStatus.FOUND);
				assertThat(mvcResult.getHeaders().getLocation()).isNotNull();
				assertThat(mvcResult.getHeaders().getLocation().getPath().split(";", 2)[0])
					.isEqualTo("/owners/" + ownerId);
			}
			assertThat(this.ownerRepository.findById(ownerId).orElseThrow().getPets())
				.filteredOn(pet -> petName.equalsIgnoreCase(pet.getName()))
				.hasSize(1);
		}
		finally {
			executor.shutdownNow();
		}
	}

	@Test
	public void testDuplicatePetNameRaceConditionIsBlocked() throws Exception {
		int ownerId = 1;
		Optional<Owner> initialOwnerOpt = ownerRepository.findById(ownerId);
		assertThat(initialOwnerOpt).isPresent();
		Owner owner = initialOwnerOpt.get();

		int initialPetCount = owner.getPets().size();
		String duplicatePetName = "ConcurrencyTestPet";

		// Ensure duplicate pet name does not exist yet
		assertThat(owner.getPet(duplicatePetName)).isNull();

		RestClient restClient = RestClient.builder().baseUrl("http://localhost:" + port).build();

		int threadCount = 2;
		ExecutorService executorService = Executors.newFixedThreadPool(threadCount);
		CountDownLatch readyLatch = new CountDownLatch(threadCount);
		CountDownLatch startLatch = new CountDownLatch(1);
		CountDownLatch doneLatch = new CountDownLatch(threadCount);

		AtomicInteger successCount = new AtomicInteger(0);
		AtomicInteger failureCount = new AtomicInteger(0);

		for (int i = 0; i < threadCount; i++) {
			executorService.submit(() -> {
				readyLatch.countDown();
				try {
					startLatch.await(); // Wait to start simultaneously

					HttpHeaders headers = new HttpHeaders();
					headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

					MultiValueMap<String, String> map = new LinkedMultiValueMap<>();
					map.add("name", duplicatePetName);
					map.add("birthDate", "2020-01-01");
					map.add("type", "cat");

					ResponseEntity<String> response = restClient.post()
						.uri("/owners/" + ownerId + "/pets/new")
						.contentType(MediaType.APPLICATION_FORM_URLENCODED)
						.body(map)
						.exchange((req, res) -> ResponseEntity.status(res.getStatusCode())
							.headers(res.getHeaders())
							.body(res.bodyTo(String.class)));

					String body = response.getBody();
					// Successful form POST redirects to owner page (3xx) or returns owner
					// page (2xx).
					// Validation failures re-render the form with "is already in use".
					boolean validationFailure = body != null && body.contains("is already in use");
					if (!validationFailure && (response.getStatusCode().is2xxSuccessful()
							|| response.getStatusCode().is3xxRedirection())) {
						successCount.incrementAndGet();
					}
					else {
						failureCount.incrementAndGet();
					}
				}
				catch (Exception e) {
					failureCount.incrementAndGet();
				}
				finally {
					doneLatch.countDown();
				}
			});
		}

		try {
			boolean ready = readyLatch.await(10, TimeUnit.SECONDS);
			assertThat(ready).isTrue();
			startLatch.countDown();
			boolean completed = doneLatch.await(10, TimeUnit.SECONDS);
			assertThat(completed).isTrue();
		}
		finally {
			executorService.shutdown();
		}

		Owner updatedOwner = ownerRepository.findById(ownerId).get();
		int newPetCount = updatedOwner.getPets().size();

		System.out.println("--- Concurrency Test Assertions ---");
		System.out.println("Successful additions: " + successCount.get());
		System.out.println("Failed additions: " + failureCount.get());
		System.out.println("Original Pet Count: " + initialPetCount);
		System.out.println("Final Pet Count: " + newPetCount);

		// With the fix, exactly ONE concurrent request must succeed
		assertThat(successCount.get()).isEqualTo(1);
		assertThat(newPetCount).isEqualTo(initialPetCount + 1);

		long countWithDuplicateName = updatedOwner.getPets()
			.stream()
			.filter(p -> duplicatePetName.equalsIgnoreCase(p.getName()))
			.count();
		assertThat(countWithDuplicateName).isEqualTo(1);
	}

}
