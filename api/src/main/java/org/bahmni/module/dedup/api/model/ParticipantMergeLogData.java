/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.model;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ParticipantMergeLogData implements Serializable {
	
	private static final long serialVersionUID = 1L;
	
	private Map<String, Map<String, List<String>>> participantData = new LinkedHashMap<>();
	
	public Map<String, Map<String, List<String>>> getParticipantData() {
		return participantData;
	}
	
	public void setParticipantData(Map<String, Map<String, List<String>>> participantData) {
		this.participantData = participantData;
	}
	
	public void addParticipantData(String participantName, Map<String, List<String>> data) {
		participantData.put(participantName, data);
	}
}
