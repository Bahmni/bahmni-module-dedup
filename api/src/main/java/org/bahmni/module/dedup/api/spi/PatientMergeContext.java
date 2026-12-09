/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.spi;

import lombok.Getter;
import org.openmrs.Patient;
import org.openmrs.person.PersonMergeLogData;

@Getter
public class PatientMergeContext {
	
	private final Patient preferred;
	
	private final Patient notPreferred;
	
	private final PersonMergeLogData mergedData;
	
	public PatientMergeContext(Patient preferred, Patient notPreferred, PersonMergeLogData mergedData) {
		this.preferred = preferred;
		this.notPreferred = notPreferred;
		this.mergedData = mergedData;
	}
	
}
