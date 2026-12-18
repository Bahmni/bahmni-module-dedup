/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.openmrs.api.PatientService;
import org.openmrs.api.context.Context;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;

class PatientMergeContextSmokeTest extends BaseModuleContextSensitiveTest {
	
	@Test
	void shouldStartContextAndLoadMergeDataset() throws Exception {
		executeDataSet("org/openmrs/api/include/PatientServiceTest-mergePatients.xml");
		
		PatientService patientService = Context.getPatientService();
		assertNotNull(patientService);
		assertNotNull(patientService.getPatient(2));
	}
}
