/*
 * Copyright 2022-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.spring.projectapi.github;

import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.boot.restclient.test.MockServerRestTemplateCustomizer;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.FileCopyUtils;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Tests for {@link GithubOperations}.
 *
 * @author Madhura Bhave
 */
class GithubOperationsTests {

	private GithubOperations operations;

	private MockServerRestTemplateCustomizer customizer;

	@BeforeEach
	void setup() {
		this.customizer = new MockServerRestTemplateCustomizer();
		this.operations = new GithubOperations(new RestTemplateBuilder(this.customizer), "test-token", "test");
	}

	@Test
	void patchProjectWhenProjectDoesNotExistThrowsException() {
		setupResourceNotFound("/project/does-not-exist?ref=test");
		assertThatExceptionOfType(NoSuchGithubProjectException.class)
			.isThrownBy(() -> this.operations.patchProjectDetails("does-not-exist", new ProjectDetails(null, null)));
	}

	@Test
	void patchProjectWhenSpringBootConfigNullDoesNotUpdate() throws Exception {
		setupProject();
		setupIndex();
		setupProjectUpdate();
		this.operations.patchProjectDetails("test-project", new ProjectDetails(null, "new body"));
	}

	@Test
	void patchProjectWhenBodyNullDoesNotUpdate() throws Exception {
		setupProject();
		setupSpringBootConfig();
		setupSpringBootConfigUpdate();
		this.operations.patchProjectDetails("test-project", new ProjectDetails("Updated Spring Boot Info", null));
	}

	@Test
	void patchProjectUpdatesBodyAndDescription() throws Exception {
		setupProject();
		setupSpringBootConfig();
		setupSpringBootConfigUpdate();
		setupIndex();
		setupProjectUpdate();
		this.operations.patchProjectDetails("test-project", new ProjectDetails("Updated Spring Boot Info", "new body"));
	}

	private void setupSpringBootConfigUpdate() throws Exception {
		setupFileUpdate("project-spring-boot-info-updated.md", "Update Spring Boot Config",
				"8c41ae6d6cfb58fd5d59291432b3d2b7b8106890");
	}

	private void setupProjectUpdate() throws Exception {
		setupFileUpdate("project-index-updated.md", "Update project index", "8be3885df06f9b66581589b6447a4d49cfb1be32");
	}

	private void setupFileUpdate(String fileName, String message, String sha) throws Exception {
		this.customizer.getServer()
			.expect(method(HttpMethod.PUT))
			.andExpect(jsonPath("$.content").value(getEncodedContent(fileName)))
			.andExpect(jsonPath("$.message").value(message))
			.andExpect(jsonPath("$.sha").value(sha))
			.andRespond(withStatus(HttpStatus.ACCEPTED));
	}

	private void setupIndex() throws Exception {
		setupFile("project-index-response.json", "/project/test-project/index.md?ref=test");
	}

	private void setupSpringBootConfig() throws Exception {
		setupFile("project-spring-boot-config-response.json", "/project/test-project/springBootConfig.md?ref=test");
	}

	private void setupProject() {
		this.customizer.getServer()
			.expect(requestTo("/project/test-project?ref=test"))
			.andExpect(method(HttpMethod.GET))
			.andRespond(withSuccess());
	}

	private void setupFile(String responseFileName, String uri) throws Exception {
		this.customizer.getServer()
			.expect(requestTo(uri))
			.andExpect(method(HttpMethod.GET))
			.andRespond(withSuccess(from(responseFileName), MediaType.APPLICATION_JSON));
	}

	private void setupResourceNotFound(String expectedUri) {
		this.customizer.getServer()
			.expect(requestTo(expectedUri))
			.andExpect(method(HttpMethod.GET))
			.andRespond(withResourceNotFound());
	}

	private String getEncodedContent(String path) throws Exception {
		return Base64.getEncoder().encodeToString(from(path));
	}

	private byte[] from(String path) throws IOException {
		ClassPathResource resource = new ClassPathResource(path, getClass());
		try (InputStream inputStream = resource.getInputStream()) {
			return FileCopyUtils.copyToByteArray(inputStream);
		}
	}

}
