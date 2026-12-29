package org.springframework.samples.petclinic.system;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ApiConfiguration.Enabled
class ApiDocumentationController {

	@GetMapping(path = ApiConfiguration.PATH + "/openapi.yaml", produces = "application/yaml")
	Resource openApi() {
		return new ClassPathResource("api-contract/openapi.yaml");
	}

}
