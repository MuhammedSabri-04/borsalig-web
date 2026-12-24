// P-10.4 – Özet rapor
package com.muhammedsabri.controller.impl;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.IReportController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoReport;
import com.muhammedsabri.service.IReportService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/admin/reports")
@RequiredArgsConstructor
public class ReportControllerImpl extends RestBaseController implements IReportController {

	private final IReportService reportService;

	@Override
	@GetMapping
	@PreAuthorize("hasAuthority('REPORT_READ')")
	public RootEntity<DtoReport> get() {
		return ok(reportService.get());
	}
}
