/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.model;

import org.openmrs.BaseChangeableOpenmrsData;
import org.openmrs.Person;

public class ParticipantMergeDataLog extends BaseChangeableOpenmrsData {
	
	private static final long serialVersionUID = 1L;
	
	private Integer participantMergeDataLogId;
	
	private Person winner;
	
	private Person loser;
	
	private String serializedMergedData;
	
	private transient ParticipantMergeLogData participantMergeLogData;
	
	public Integer getParticipantMergeDataLogId() {
		return participantMergeDataLogId;
	}
	
	public void setParticipantMergeDataLogId(Integer participantMergeDataLogId) {
		this.participantMergeDataLogId = participantMergeDataLogId;
	}
	
	public Person getWinner() {
		return winner;
	}
	
	public void setWinner(Person winner) {
		this.winner = winner;
	}
	
	public Person getLoser() {
		return loser;
	}
	
	public void setLoser(Person loser) {
		this.loser = loser;
	}
	
	public String getSerializedMergedData() {
		return serializedMergedData;
	}
	
	public void setSerializedMergedData(String serializedMergedData) {
		this.serializedMergedData = serializedMergedData;
	}
	
	public ParticipantMergeLogData getParticipantMergeLogData() {
		return participantMergeLogData;
	}
	
	public void setParticipantMergeLogData(ParticipantMergeLogData participantMergeLogData) {
		this.participantMergeLogData = participantMergeLogData;
	}
	
	@Override
	public Integer getId() {
		return getParticipantMergeDataLogId();
	}
	
	@Override
	public void setId(Integer id) {
		setParticipantMergeDataLogId(id);
	}
}
