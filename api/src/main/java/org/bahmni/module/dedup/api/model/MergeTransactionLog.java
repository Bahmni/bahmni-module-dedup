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
import org.openmrs.Patient;
import org.openmrs.User;

import java.util.Date;

public class MergeTransactionLog extends BaseOpenmrsObject {
	
	private Integer id;
	
	private Date dateStarted;
	
	private Date dateCompleted;
	
	private User requester;
	
	private Patient retainedPatient;
	
	private Patient mergedPatient;
	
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
	
	public User getRequester() {
		return requester;
	}
	
	public void setRequester(User requester) {
		this.requester = requester;
	}
	
	public Patient getRetainedPatient() {
		return retainedPatient;
	}
	
	public void setRetainedPatient(Patient retainedPatient) {
		this.retainedPatient = retainedPatient;
	}
	
	public Patient getMergedPatient() {
		return mergedPatient;
	}
	
	public void setMergedPatient(Patient mergedPatient) {
		this.mergedPatient = mergedPatient;
	}
	
	public MergeTransactionStatus getStatus() {
		return status;
	}
	
	public void setStatus(MergeTransactionStatus status) {
		this.status = status;
	}
}
