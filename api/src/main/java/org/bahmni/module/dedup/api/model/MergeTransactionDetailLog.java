/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * 			v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * 			obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * 			the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * 			Copyright (C) Thoughtworks Inc.
 */
package org.bahmni.module.dedup.api.model;

import org.bahmni.module.dedup.api.constants.MergeConstants;
import org.openmrs.BaseOpenmrsObject;

public class MergeTransactionDetailLog extends BaseOpenmrsObject {
	
	private Integer id;
	
	private MergeTransactionLog mergeTransactionLog;
	
	private String system;
	
	private MergeStepStatus status;
	
	private String info;
	
	@Override
	public Integer getId() {
		return id;
	}
	
	@Override
	public void setId(Integer id) {
		this.id = id;
	}
	
	public MergeTransactionLog getMergeTransactionLog() {
		return mergeTransactionLog;
	}
	
	public void setMergeTransactionLog(MergeTransactionLog mergeTransactionLog) {
		this.mergeTransactionLog = mergeTransactionLog;
	}
	
	public String getSystem() {
		return system;
	}
	
	public void setSystem(String system) {
		this.system = system;
	}
	
	public MergeStepStatus getStatus() {
		return status;
	}
	
	public void setStatus(MergeStepStatus status) {
		this.status = status;
	}
	
	public String getInfo() {
		return info;
	}
	
	public void setInfo(String info) {
		this.info = info != null && info.length() > MergeConstants.MAX_LOG_INFO_LENGTH
		        ? info.substring(0, MergeConstants.MAX_LOG_INFO_LENGTH)
		        : info;
	}
}
