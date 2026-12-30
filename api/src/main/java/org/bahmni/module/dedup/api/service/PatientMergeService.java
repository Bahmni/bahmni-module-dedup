/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.service;

import org.openmrs.Patient;
import org.openmrs.api.APIException;
import org.openmrs.serialization.SerializationException;
import org.openmrs.util.PrivilegeConstants;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

public interface PatientMergeService {
	
	@PreAuthorize("hasPermission(#preferred, '" + PrivilegeConstants.EDIT_PATIENTS + "') and hasPermission(#notPreferred, '"
	        + PrivilegeConstants.EDIT_PATIENTS + "')")
	void validateMerge(Patient preferred, Patient notPreferred) throws APIException;
	
	@PreAuthorize("hasPermission(#preferred, '" + PrivilegeConstants.EDIT_PATIENTS + "') and hasPermission(#notPreferred, '"
	        + PrivilegeConstants.EDIT_PATIENTS + "')")
	void mergePatients(Patient preferred, Patient notPreferred) throws APIException, SerializationException;
	
	@PreAuthorize("hasPermission(#preferred, '" + PrivilegeConstants.EDIT_PATIENTS + "') and hasPermission(#notPreferred, '"
	        + PrivilegeConstants.EDIT_PATIENTS + "')")
	void mergePatients(Patient preferred, Patient notPreferred, List<String> attributesToIgnore)
	        throws APIException, SerializationException;
}
