package org.springframework.samples.petclinic;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.aot.DisabledInAotMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = { "petclinic.api.enabled=true", "petclinic.api.browser-origin=https://clinic.example",
		"spring.datasource.url=jdbc:h2:mem:clinic-coexistence" })
@AutoConfigureMockMvc
@DisabledInAotMode
class ClinicCoexistenceTests {

	@Autowired
	private MockMvc mvc;

	@Test
	void bothChannelsShareWritesAndRejectionsAndMvcSurvivesApiRollback() throws Exception {
		this.mvc.perform(post("/owners/1/edit").param("city", "Coexistence City"))
			.andExpect(redirectedUrl("/owners/1"));
		this.mvc.perform(get("/api/v1/owners/1")).andExpect(jsonPath("$.city").value("Coexistence City"));

		String pet = """
				{"name":"Coexistence Pet","birthDate":"2020-01-01","typeId":1}
				""";
		String location = this.mvc
			.perform(post("/api/v1/owners/1/pets").contentType(MediaType.APPLICATION_JSON).content(pet))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getHeader("Location");
		this.mvc.perform(get("/owners/1")).andExpect(content().string(containsString("Coexistence Pet")));
		String mvcVisit = location.substring("/api/v1".length()) + "/visits/new";
		this.mvc.perform(post(mvcVisit).param("description", "Booked in MVC").param("date", ""))
			.andExpect(redirectedUrl("/owners/1"));
		this.mvc.perform(get(location))
			.andExpect(jsonPath("$.visits[0].description").value("Booked in MVC"))
			.andExpect(jsonPath("$.visits[0].date").value(LocalDate.now().plusDays(1).toString()));

		String duplicate = "COEXISTENCE PET";
		this.mvc
			.perform(post("/owners/1/pets/new").param("name", duplicate)
				.param("type", "cat")
				.param("birthDate", "2020-01-01"))
			.andExpect(model().attributeHasFieldErrorCode("pet", "name", "duplicate"));
		this.mvc
			.perform(post("/api/v1/owners/1/pets").contentType(MediaType.APPLICATION_JSON)
				.content(pet.replace("Coexistence Pet", duplicate)))
			.andExpect(status().isConflict());
		this.mvc
			.perform(post(mvcVisit).param("description", "Rejected visit").param("date", LocalDate.now().toString()))
			.andExpect(model().attributeHasFieldErrorCode("visit", "date", "typeMismatch.visitDate"));
		this.mvc
			.perform(post(location + "/visits").contentType(MediaType.APPLICATION_JSON)
				.content("{\"description\":\"Rejected visit\",\"date\":\"" + LocalDate.now() + "\"}"))
			.andExpect(status().isBadRequest());
		this.mvc.perform(get("/api/v1/owners/1")).andExpect(jsonPath("$.pets.length()").value(2));
		this.mvc.perform(get(location)).andExpect(jsonPath("$.visits.length()").value(1));

		try (var disabled = new SpringApplicationBuilder(PetClinicApplication.class).run("--server.port=0",
				"--server.address=127.0.0.1", "--spring.docker.compose.enabled=false", "--spring.sql.init.mode=never",
				"--spring.datasource.url=jdbc:h2:mem:clinic-coexistence", "--petclinic.api.enabled=false")) {
			MockMvc mvcWithoutApi = MockMvcBuilders.webAppContextSetup((WebApplicationContext) disabled).build();
			mvcWithoutApi.perform(get(location)).andExpect(status().isNotFound());
			mvcWithoutApi.perform(get("/api/v1/openapi.yaml")).andExpect(status().isNotFound());
			mvcWithoutApi.perform(get("/owners/1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Coexistence City")))
				.andExpect(content().string(containsString("Booked in MVC")))
				.andExpect(content().string(not(containsString("Rejected visit"))));
		}
	}

}
