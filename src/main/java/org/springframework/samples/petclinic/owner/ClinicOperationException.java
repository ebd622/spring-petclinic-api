package org.springframework.samples.petclinic.owner;

import java.util.List;
import java.util.Set;

import jakarta.validation.ConstraintViolation;

import org.springframework.validation.Errors;

public final class ClinicOperationException extends RuntimeException {

	public enum Kind {

		NOT_FOUND, INVALID_INPUT, DUPLICATE_PET

	}

	public record FieldIssue(String field, String code) {
	}

	private final Kind kind;

	private final List<FieldIssue> issues;

	private ClinicOperationException(Kind kind, List<FieldIssue> issues) {
		super(kind.name());
		this.kind = kind;
		this.issues = List.copyOf(issues);
	}

	public static ClinicOperationException notFound() {
		return new ClinicOperationException(Kind.NOT_FOUND, List.of());
	}

	public static ClinicOperationException invalid(String field, String code) {
		return new ClinicOperationException(Kind.INVALID_INPUT, List.of(new FieldIssue(field, code)));
	}

	static void rejectInvalid(Errors errors) {
		if (errors.hasFieldErrors()) {
			throw new ClinicOperationException(Kind.INVALID_INPUT,
					errors.getFieldErrors()
						.stream()
						.map(error -> new FieldIssue(error.getField(), error.getCode()))
						.distinct()
						.toList());
		}
	}

	static void rejectInvalid(Set<? extends ConstraintViolation<?>> violations) {
		if (!violations.isEmpty()) {
			throw new ClinicOperationException(Kind.INVALID_INPUT,
					violations.stream()
						.map(violation -> new FieldIssue(violation.getPropertyPath().toString(),
								violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName()))
						.distinct()
						.toList());
		}
	}

	static ClinicOperationException duplicatePet() {
		return new ClinicOperationException(Kind.DUPLICATE_PET, List.of(new FieldIssue("name", "duplicate")));
	}

	public Kind kind() {
		return this.kind;
	}

	public List<FieldIssue> issues() {
		return this.issues;
	}

}
