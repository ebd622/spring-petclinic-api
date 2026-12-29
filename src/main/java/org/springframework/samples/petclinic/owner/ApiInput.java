package org.springframework.samples.petclinic.owner;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import tools.jackson.databind.JsonNode;

record ApiInput(JsonNode body) {

	ApiInput {
		if (!body.isObject()) {
			throw ClinicOperationException.invalid("body", "invalid");
		}
	}

	String text(String field) {
		JsonNode value = this.body.get(field);
		if (value == null || value.isNull()) {
			return null;
		}
		if (!value.isString()) {
			throw ClinicOperationException.invalid(field, "invalid");
		}
		return value.asString();
	}

	LocalDate date(String field) {
		String date = text(field);
		if (date == null) {
			throw ClinicOperationException.invalid(field, "required");
		}
		try {
			if (date.length() == 10) {
				return LocalDate.parse(date);
			}
		}
		catch (DateTimeParseException ex) {
			throw ClinicOperationException.invalid(field, "invalid");
		}
		throw ClinicOperationException.invalid(field, "invalid");
	}

	int id(String field) {
		JsonNode value = this.body.get(field);
		if (value == null || value.isNull()) {
			throw ClinicOperationException.invalid(field, "required");
		}
		if (!value.isIntegralNumber() || !value.canConvertToInt()) {
			throw ClinicOperationException.invalid(field, "invalid");
		}
		return positiveId(value.asInt(), field);
	}

	static int positiveId(int id, String field) {
		if (id < 1) {
			throw ClinicOperationException.invalid(field, "invalid");
		}
		return id;
	}

	boolean contains(String field) {
		return this.body.has(field);
	}

}
