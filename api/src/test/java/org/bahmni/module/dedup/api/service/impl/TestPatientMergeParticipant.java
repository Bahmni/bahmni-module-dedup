/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.service.impl;

import org.bahmni.module.dedup.api.spi.PatientMergeContext;
import org.bahmni.module.dedup.api.spi.PatientMergeParticipant;

import java.util.HashMap;
import java.util.Map;

public class TestPatientMergeParticipant implements PatientMergeParticipant {
	
	private final Map<String, Integer> invocationHistory = new HashMap<>();
	
	@Override
	public void validateMerge(PatientMergeContext context) {
		invocationHistory.put("validateMerge", 1);
		context.record("validate", "v1");
		System.out.println("Test validate Merge");
	}
	
	@Override
	public void beforeCoreMerge(PatientMergeContext context) {
		invocationHistory.put("beforeCoreMerge", 1);
		context.record("before", "b1", "b2");
		System.out.println("Test before Merge");
	}
	
	@Override
	public void onCoreMerged(PatientMergeContext context) {
		invocationHistory.put("onCoreMerged", 1);
		context.record("core", "c1");
		System.out.println("Test on core merged");
	}
	
	@Override
	public int getOrder() {
		return 0;
	}
	
	public Map<String, Integer> invocationHistory() {
		return invocationHistory;
	}
}
