package org.springframework.samples.petclinic.system;

import java.io.IOException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

@Configuration(proxyBeanMethods = false)
@ApiConfiguration.Enabled
public class ApiConfiguration {

	public static final String PATH = "/api/v1";

	private static final Set<String> READ_METHODS = Set.of("GET", "HEAD");

	private final String browserOrigin;

	ApiConfiguration(@Value("${petclinic.api.browser-origin:}") String origin) {
		this.browserOrigin = validateOrigin(origin);
	}

	@Target(ElementType.TYPE)
	@Retention(RetentionPolicy.RUNTIME)
	@ConditionalOnProperty(name = "petclinic.api.enabled", havingValue = "true")
	public @interface Enabled {

	}

	@Bean
	ApiProblemHandler apiProblemHandler(JsonMapper mapper) {
		return new ApiProblemHandler(mapper);
	}

	@Bean
	OncePerRequestFilter apiBoundaryFilter(ApiProblemHandler problems) {
		return new OncePerRequestFilter() {
			@Override
			protected boolean shouldNotFilter(HttpServletRequest request) {
				return !isApiRequest(request);
			}

			@Override
			protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
					throws IOException, ServletException {
				response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
				List<String> origins = Collections.list(request.getHeaders(HttpHeaders.ORIGIN));
				if (!READ_METHODS.contains(request.getMethod()) && !origins.isEmpty()
						&& !origins.equals(List.of(ApiConfiguration.this.browserOrigin))) {
					problems.write(response, HttpStatus.FORBIDDEN, List.of());
					return;
				}
				chain.doFilter(request, response);
			}
		};
	}

	static boolean isApiRequest(HttpServletRequest request) {
		String path = UrlPathHelper.defaultInstance.getPathWithinApplication(request);
		return PATH.equals(path) || path.startsWith(PATH + "/");
	}

	private static String validateOrigin(String value) {
		String message = "petclinic.api.browser-origin must be an HTTP(S) origin (scheme, host, optional port)";
		URI uri;
		try {
			uri = URI.create(value);
		}
		catch (IllegalArgumentException ex) {
			throw new IllegalArgumentException(message);
		}
		String scheme = uri.getScheme();
		String host = uri.getHost();
		int port = uri.getPort();
		if (!("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) || host == null
				|| !uri.getRawAuthority().equals(host + (port == -1 ? "" : ":" + port)) || !"".equals(uri.getRawPath())
				|| uri.getRawQuery() != null || uri.getRawFragment() != null || port == 0 || port > 65535) {
			throw new IllegalArgumentException(message);
		}
		boolean defaultPort = port == -1 || (port == 80 && "http".equalsIgnoreCase(scheme))
				|| (port == 443 && "https".equalsIgnoreCase(scheme));
		return (scheme + "://" + host + (defaultPort ? "" : ":" + port)).toLowerCase(Locale.ROOT);
	}

}
