/*
 * Copyright 2017-2024 the original author or authors.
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
package org.springframework.data.web;

import static org.assertj.core.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.core.SpringProperties;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.data.web.ProjectingJackson2HttpMessageConverterUnitTests.SampleInterface;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.support.DefaultDataBinderFactory;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Unit tests for {@link ProxyingHandlerMethodArgumentResolver}.
 *
 * @author Oliver Gierke
 * @soundtrack Karlijn Langendijk & Sönke Meinen - Englishman In New York (Sting,
 *             https://www.youtube.com/watch?v=O7LZsqrnaaA)
 */
public class ProxyingHandlerMethodArgumentResolverUnitTests {

	ProxyingHandlerMethodArgumentResolver resolver = new ProxyingHandlerMethodArgumentResolver(
			() -> new DefaultConversionService(), true);

	@Test // DATACMNS-776
	void supportAnnotatedInterface() throws Exception {

		var method = Controller.class.getMethod("with", AnnotatedInterface.class);
		var parameter = new MethodParameter(method, 0);

		assertThat(resolver.supportsParameter(parameter)).isTrue();
	}

	@Test // DATACMNS-776
	void supportsUnannotatedInterfaceFromUserPackage() throws Exception {

		var method = Controller.class.getMethod("with", SampleInterface.class);
		var parameter = new MethodParameter(method, 0);

		assertThat(resolver.supportsParameter(parameter)).isTrue();
	}

	@Test // DATACMNS-776
	void doesNotSupportUnannotatedInterfaceFromSpringNamespace() throws Exception {

		var method = Controller.class.getMethod("with", UnannotatedInterface.class);
		var parameter = new MethodParameter(method, 0);

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // DATACMNS-776
	void doesNotSupportCoreJavaType() throws Exception {

		var method = Controller.class.getMethod("with", List.class);
		var parameter = new MethodParameter(method, 0);

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // GH-3495
	void limitsCollectionSizeForDataBinding() throws Exception {

		var request = new MockHttpServletRequest();
		request.addParameter("names[0]", "Dave");
		request.addParameter("tags[100000]", "Spring");

		var result = resolve(resolver, request);

		assertThat(result.getNames()).containsExactly("Dave");
		assertThat(result.getTags()).isNullOrEmpty();
	}

	@Test // GH-3495
	void considersCollectionSizeLimitConfiguredViaSpringProperties() throws Exception {

		SpringProperties.setProperty(ProxyingHandlerMethodArgumentResolver.COLLECTION_SIZE_LIMIT_PARAM, "4");

		try {

			var resolver = new ProxyingHandlerMethodArgumentResolver(() -> new DefaultConversionService(), true);

			var request = new MockHttpServletRequest();
			request.addParameter("names[3]", "Dave");
			request.addParameter("tags[4]", "Spring");

			var result = resolve(resolver, request);

			assertThat(result.getNames()).hasSize(4).endsWith("Dave");
			assertThat(result.getTags()).isNullOrEmpty();

		} finally {
			SpringProperties.setProperty(ProxyingHandlerMethodArgumentResolver.COLLECTION_SIZE_LIMIT_PARAM, null);
		}
	}

	private static AnnotatedInterfaceWithCollections resolve(ProxyingHandlerMethodArgumentResolver resolver,
			MockHttpServletRequest request) throws Exception {

		var method = Controller.class.getMethod("with", AnnotatedInterfaceWithCollections.class);
		var parameter = new MethodParameter(method, 0);

		return (AnnotatedInterfaceWithCollections) resolver.resolveArgument(parameter, new ModelAndViewContainer(),
				new ServletWebRequest(request), new DefaultDataBinderFactory(null));
	}

	@ProjectedPayload
	interface AnnotatedInterface {}

	@ProjectedPayload
	interface AnnotatedInterfaceWithCollections {

		List<String> getNames();

		List<String> getTags();
	}

	interface UnannotatedInterface {}

	interface Controller {

		void with(AnnotatedInterface param);

		void with(UnannotatedInterface param);

		void with(SampleInterface param);

		void with(AnnotatedInterfaceWithCollections param);

		void with(List<Object> param);
	}
}
