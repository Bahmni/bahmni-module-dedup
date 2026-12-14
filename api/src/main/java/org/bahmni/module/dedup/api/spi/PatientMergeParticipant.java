/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.spi;

import org.springframework.core.Ordered;

public interface PatientMergeParticipant extends Ordered {
	
	/**
	 * Runs BEFORE any DB mutations. Throw a domain exception to abort the merge. Example: Pharmacy
	 * module blocks merge if both patients have contradicting prescriptions - e.g IV and Diuretics.
	 */
	
	void validateMerge(PatientMergeContext context);
	
	/**
	 * Runs inside the transaction right before the core patient record is marked merged. Useful for
	 * modules that need the pre-merge state of both records.
	 */
	
	void beforeCoreMerge(PatientMergeContext context);
	
	/**
	 * Runs inside the same transaction after core changes, to repoint foreign keys * (e.g.,
	 * appointments, careplan(s) .. ).
	 */
	
	void onCoreMerged(PatientMergeContext context);
	
	default String getName() {
		return getClass().getSimpleName();
	}
	
}
