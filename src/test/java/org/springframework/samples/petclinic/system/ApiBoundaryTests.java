package org.springframework.samples.petclinic.system;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.samples.petclinic.PetClinicApplication;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ApiBoundaryTests {

	@Test
	void enablementFailsWithoutAnExplicitValidBrowserOrigin() {
		var context = new ApplicationContextRunner().withUserConfiguration(ApiConfiguration.class)
			.withPropertyValues("petclinic.api.enabled=true");
		context.run(application -> assertThat(application.getStartupFailure()).hasRootCauseMessage(
				"petclinic.api.browser-origin must be an HTTP(S) origin (scheme, host, optional port)"));
		context.withPropertyValues("petclinic.api.browser-origin=https://clinic.example/path")
			.run(application -> assertThat(application.getStartupFailure()).hasRootCauseMessage(
					"petclinic.api.browser-origin must be an HTTP(S) origin (scheme, host, optional port)"));
	}

	@Nested
	@SpringBootTest(classes = PetClinicApplication.class)
	@AutoConfigureMockMvc
	class Disabled {

		@Autowired
		private MockMvc mvc;

		@Test
		void doesNotPublishApiOrContractByDefault() throws Exception {
			this.mvc.perform(get("/api/v1/vets")).andExpect(status().isNotFound());
			this.mvc.perform(get("/api/v1/openapi.yaml")).andExpect(status().isNotFound());
			this.mvc.perform(get("/vets")).andExpect(status().isOk());
		}

		@Test
		void exposesHealthButNotOtherOperationalEndpoints() throws Exception {
			this.mvc.perform(get("/actuator/health")).andExpect(status().isOk());
			this.mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
			this.mvc.perform(get("/actuator/metrics")).andExpect(status().isNotFound());
		}

	}

	@Nested
	@SpringBootTest(classes = PetClinicApplication.class,
			properties = { "petclinic.api.enabled=true", "petclinic.api.browser-origin=https://clinic.example" })
	@AutoConfigureMockMvc
	class Enabled {

		@Autowired
		private MockMvc mvc;

		@Test
		void onlyGrantsSameOriginBrowserAccessAndKeepsNonBrowserClientsWorking() throws Exception {
			this.mvc.perform(get("/api/v1/vets")).andExpect(status().isOk());
			this.mvc.perform(get("/api/v1/vets").header(HttpHeaders.ORIGIN, "https://clinic.example"))
				.andExpect(status().isOk());
			this.mvc.perform(get("/api/v1/vets").header(HttpHeaders.ORIGIN, "https://other.example"))
				.andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
			this.mvc
				.perform(post("/api/v1/owners").contentType(MediaType.APPLICATION_JSON)
					.content("{}")
					.header(HttpHeaders.ORIGIN, "https://other.example"))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
			this.mvc
				.perform(post("/api/v1/owners").contentType(MediaType.APPLICATION_JSON)
					.content("{}")
					.header(HttpHeaders.ORIGIN, "https://clinic.example"))
				.andExpect(status().isBadRequest());
			this.mvc
				.perform(options("/api/v1/owners").header(HttpHeaders.ORIGIN, "https://other.example")
					.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
				.andExpect(status().isForbidden());
		}

		@Test
		void publishesOnlyTheVersionedContractAndScopesProblemsToTheApi() throws Exception {
			this.mvc.perform(get("/api/v1/openapi.yaml"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("openapi: 3.0.3")));
			this.mvc.perform(get("/openapi.yaml")).andExpect(status().isNotFound());
			this.mvc.perform(get("/api/v1/absent"))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
			this.mvc.perform(delete("/api/v1/owners/1"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(header().exists(HttpHeaders.ALLOW))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
			this.mvc.perform(post("/api/v1/owners").contentType(MediaType.TEXT_PLAIN).content("secret value"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().string(not(containsString("secret value"))));
			this.mvc.perform(post("/api/v1/owners").contentType(MediaType.APPLICATION_JSON).content("{secret value"))
				.andExpect(status().isBadRequest())
				.andExpect(content().string(not(containsString("secret value"))));
			this.mvc.perform(get("/vets.html").param("page", "invalid"))
				.andExpect(status().isBadRequest())
				.andExpect(header().doesNotExist(HttpHeaders.CONTENT_TYPE));
		}

	}

}
