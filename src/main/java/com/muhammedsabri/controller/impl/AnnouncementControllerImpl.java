// P-10.1 – Duyuru listesi ve yönetimi
package com.muhammedsabri.controller.impl;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.IAnnouncementController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoAnnouncement;
import com.muhammedsabri.dto.DtoAnnouncementIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.model.User;
import com.muhammedsabri.service.IAnnouncementService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// Listede @PreAuthorize yok: duyuruları giriş yapmış herkes okur (FR-ANN-01).
@RestController
@RequestMapping("/api/v1/announcements")
@RequiredArgsConstructor
public class AnnouncementControllerImpl extends RestBaseController implements IAnnouncementController {

	private final IAnnouncementService announcementService;

	@Override
	@GetMapping
	public RootEntity<DtoPage<DtoAnnouncement>> list(@Valid @ParameterObject DtoPageIU page) {
		return ok(announcementService.list(page));
	}

	@Override
	@PostMapping
	@PreAuthorize("hasAuthority('ANNOUNCEMENT_CREATE')")
	public RootEntity<DtoAnnouncement> create(@Valid @RequestBody DtoAnnouncementIU request,
			@AuthenticationPrincipal User currentUser) {
		return ok(announcementService.create(currentUser.getId(), request));
	}

	@Override
	@PutMapping("/{id}")
	@PreAuthorize("hasAuthority('ANNOUNCEMENT_UPDATE')")
	public RootEntity<DtoAnnouncement> update(@PathVariable Long id, @Valid @RequestBody DtoAnnouncementIU request) {
		return ok(announcementService.update(id, request));
	}

	@Override
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('ANNOUNCEMENT_DELETE')")
	public RootEntity<Void> delete(@PathVariable Long id) {
		announcementService.delete(id);
		return ok(null);
	}
}
