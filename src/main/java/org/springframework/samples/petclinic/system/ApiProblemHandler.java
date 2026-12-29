package org.springframework.samples.petclinic.system;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.samples.petclinic.owner.ClinicOperationException;
import org.springframework.samples.petclinic.owner.ClinicOperationException.FieldIssue;
import org.springframework.web.ErrorResponse;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;

final class ApiProblemHandler implements HandlerExceptionResolver, Ordered {

	private static final Logger logger = LoggerFactory.getLogger(ApiProblemHandler.class);

	private final JsonMapper mapper;

	ApiProblemHandler(JsonMapper mapper) {
		this.mapper = mapper;
	}

	@Override
	public int getOrder() {
		return Ordered.HIGHEST_PRECEDENCE;
	}

	@Override
	public ModelAndView resolveException(HttpServletRequest request, HttpServletResponse response, Object handler,
			Exception exception) {
		if (!ApiConfiguration.isApiRequest(request) || response.isCommitted()) {
			return null;
		}
		HttpStatusCode status;
		List<FieldIssue> issues = List.of();
		if (exception instanceof ClinicOperationException operation) {
			status = switch (operation.kind()) {
				case NOT_FOUND -> HttpStatus.NOT_FOUND;
				case INVALID_INPUT -> HttpStatus.BAD_REQUEST;
				case DUPLICATE_PET -> HttpStatus.CONFLICT;
			};
			issues = operation.issues();
		}
		else if (exception instanceof MethodArgumentTypeMismatchException mismatch) {
			status = HttpStatus.BAD_REQUEST;
			issues = List.of(new FieldIssue(mismatch.getName(), "invalid"));
		}
		else if (exception instanceof HttpMessageNotReadableException) {
			status = HttpStatus.BAD_REQUEST;
		}
		else if (exception instanceof ErrorResponse error) {
			status = error.getStatusCode();
			error.getHeaders().forEach((name, values) -> values.forEach(value -> response.addHeader(name, value)));
		}
		else {
			status = HttpStatus.INTERNAL_SERVER_ERROR;
		}
		if (status.is5xxServerError()) {
			logger.error("API request failed", exception);
		}
		write(response, status, issues);
		return new ModelAndView();
	}

	void write(HttpServletResponse response, HttpStatusCode status, List<FieldIssue> issues) {
		ProblemDetail problem = ProblemDetail.forStatus(status);
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("type", problem.getType());
		body.put("title", problem.getTitle());
		body.put("status", problem.getStatus());
		if (!issues.isEmpty()) {
			body.put("errors", issues.stream().map(ApiProblemHandler::describe).toList());
		}
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		try {
			response.getOutputStream().write(this.mapper.writeValueAsBytes(body));
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Could not write API problem response", ex);
		}
	}

	private static Map<String, String> describe(FieldIssue issue) {
		String code = switch (issue.code().toLowerCase(Locale.ROOT)) {
			case "notblank", "required" -> "required";
			case "duplicate" -> "duplicate";
			case "unknown" -> "unknown";
			case "size" -> "size";
			default -> "invalid";
		};
		String message = switch (code) {
			case "required" -> "A value is required.";
			case "duplicate" -> "A pet with this name already exists for the owner.";
			case "unknown" -> "The value does not identify a catalog entry.";
			case "size" -> "The value exceeds the allowed length.";
			default -> "The value is invalid.";
		};
		return Map.of("field", issue.field(), "code", code, "message", message);
	}

}
