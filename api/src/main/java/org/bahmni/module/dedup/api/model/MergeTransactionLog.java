/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.model;

import org.openmrs.BaseOpenmrsObject;

import java.util.Date;

public class MergeTransactionLog extends BaseOpenmrsObject {
	
	private Integer id;
	
	private Date dateStarted;
	
	private Date dateCompleted;
	
	private String requester;
	
	private String retainedPatientUuid;
	
	private String mergedPatientUuid;
	
	private MergeTransactionStatus status;
	
	@Override
	public Integer getId() {
		return id;
	}
	
	@Override
	public void setId(Integer id) {
		this.id = id;
	}
	
	public Date getDateStarted() {
		return dateStarted;
	}
	
	public void setDateStarted(Date dateStarted) {
		this.dateStarted = dateStarted;
	}
	
	public Date getDateCompleted() {
		return dateCompleted;
	}
	
	public void setDateCompleted(Date dateCompleted) {
		this.dateCompleted = dateCompleted;
	}
	
	public String getRequester() {
		return requester;
	}
	
	public void setRequester(String requester) {
		this.requester = requester;
	}
	
	public String getRetainedPatientUuid() {
		return retainedPatientUuid;
	}
	
	public void setRetainedPatientUuid(String retainedPatientUuid) {
		this.retainedPatientUuid = retainedPatientUuid;
	}
	
	public String getMergedPatientUuid() {
		return mergedPatientUuid;
	}
	
	public void setMergedPatientUuid(String mergedPatientUuid) {
		this.mergedPatientUuid = mergedPatientUuid;
	}
	
	public MergeTransactionStatus getStatus() {
		return status;
	}
	
	public void setStatus(MergeTransactionStatus status) {
		this.status = status;
	}
}
