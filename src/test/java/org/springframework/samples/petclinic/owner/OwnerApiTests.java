package org.springframework.samples.petclinic.owner;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.samples.petclinic.PetClinicApplication;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = PetClinicApplication.class,
		properties = { "petclinic.api.enabled=true", "petclinic.api.browser-origin=https://clinic.example" })
@AutoConfigureMockMvc
class OwnerApiTests {

	private static final String OWNERS = "/api/v1/owners";

	@Autowired
	private MockMvc mvc;

	@Test
	void searchesByTrimmedPrefixAndReturnsStableSummaryPages() throws Exception {
		this.mvc.perform(get(OWNERS).param("lastName", "  Dav  "))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].id", contains(2, 4)))
			.andExpect(jsonPath("$.items[0].pets").doesNotExist())
			.andExpect(jsonPath("$.pageSize").value(5));
		this.mvc.perform(get(OWNERS).param("page", "2"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].id", contains(6, 7, 8, 9, 10)));
		this.mvc.perform(get(OWNERS).param("lastName", "NobodyHere"))
			.andExpect(jsonPath("$.items").isEmpty())
			.andExpect(jsonPath("$.totalPages").value(0));
		this.mvc.perform(get(OWNERS).param("lastName", "Dav").param("page", "2147483647"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items").isEmpty())
			.andExpect(jsonPath("$.totalItems").value(2));
		this.mvc.perform(get(OWNERS).param("page", "0"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("page"));
	}

	@Test
	void createsAndUpdatesOnlyOwnerContactFields() throws Exception {
		String fields = """
				{"firstName":"Casey","lastName":"ApiOwner","address":"1 Test Lane",
				"city":"Madison","telephone":"0123456789","id":1,"pets":[{"name":"Injected"}]}
				""";
		String location = this.mvc.perform(post(OWNERS).contentType(MediaType.APPLICATION_JSON).content(fields))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.telephone").value("0123456789"))
			.andExpect(jsonPath("$.pets").isEmpty())
			.andReturn()
			.getResponse()
			.getHeader("Location");
		this.mvc
			.perform(put(location).contentType(MediaType.APPLICATION_JSON).content(fields.replace("Madison", "Paris")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.city").value("Paris"));
		this.mvc.perform(put(location).contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.length()").value(5));
		this.mvc.perform(get(location)).andExpect(jsonPath("$.city").value("Paris"));
		this.mvc.perform(get(OWNERS + "/999999")).andExpect(status().isNotFound());
	}

	@Test
	void managesPetsAndVisitsWithOwnerScopeAndNoPartialWrites() throws Exception {
		this.mvc.perform(get("/api/v1/pet-types"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[*].name", contains("bird", "cat", "dog", "hamster", "lizard", "snake")));
		String fields = """
				{"name":"ApiPet","birthDate":"2020-01-01","typeId":2}
				""";
		String location = this.mvc
			.perform(post(OWNERS + "/1/pets").contentType(MediaType.APPLICATION_JSON).content(fields))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.type.name").value("dog"))
			.andReturn()
			.getResponse()
			.getHeader("Location");
		this.mvc
			.perform(post(OWNERS + "/1/pets").contentType(MediaType.APPLICATION_JSON)
				.content(fields.replace("ApiPet", "apipet")))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.errors[0].field").value("name"));
		this.mvc.perform(put(location).contentType(MediaType.APPLICATION_JSON).content(fields.replace(":2", ":999999")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("typeId"));
		this.mvc
			.perform(post(location + "/visits").contentType(MediaType.APPLICATION_JSON)
				.content("{\"description\":\"Routine check\"}"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.date").value(LocalDate.now().plusDays(1).toString()));
		this.mvc
			.perform(post(location + "/visits").contentType(MediaType.APPLICATION_JSON)
				.content("{\"date\":null,\"description\":\"Rejected\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("date"));
		this.mvc.perform(put(location).contentType(MediaType.APPLICATION_JSON).content(fields.replace(":2", ":1")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.type.name").value("cat"));
		this.mvc.perform(get(location)).andExpect(jsonPath("$.visits[*].description", contains("Routine check")));
		this.mvc.perform(get(OWNERS + "/1")).andExpect(jsonPath("$.pets.length()").value(2));
		this.mvc.perform(get(location.replace("/owners/1/", "/owners/2/"))).andExpect(status().isNotFound());
		this.mvc
			.perform(post(location.replace("/owners/1/", "/owners/2/") + "/visits")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"description\":\"Wrong owner\"}"))
			.andExpect(status().isNotFound());
	}

}
