package org.springframework.samples.petclinic.vet;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.samples.petclinic.PetClinicApplication;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = PetClinicApplication.class,
		properties = { "petclinic.api.enabled=true", "petclinic.api.browser-origin=https://clinic.example" })
@AutoConfigureMockMvc
class VetApiTests {

	@Autowired
	private MockMvc mvc;

	@Test
	void listsVetsInStablePagesWithoutChangingLegacyListing() throws Exception {
		this.mvc.perform(get("/vets")).andExpect(jsonPath("$.vetList.length()").value(6));
		this.mvc.perform(get("/api/v1/vets"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].id", contains(1, 2, 3, 4, 5)))
			.andExpect(jsonPath("$.items[1].specialties", contains("radiology")))
			.andExpect(jsonPath("$.page").value(1))
			.andExpect(jsonPath("$.pageSize").value(5))
			.andExpect(jsonPath("$.totalItems").value(6))
			.andExpect(jsonPath("$.totalPages").value(2));
		this.mvc.perform(get("/api/v1/vets?page=2")).andExpect(jsonPath("$.items[*].id", contains(6)));
		this.mvc.perform(get("/api/v1/vets?page=3")).andExpect(jsonPath("$.items").isEmpty());
		this.mvc.perform(get("/api/v1/vets?page=oops")).andExpect(status().isBadRequest());
	}

}
