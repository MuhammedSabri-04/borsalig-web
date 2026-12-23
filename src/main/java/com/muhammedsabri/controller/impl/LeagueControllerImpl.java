// P-8.2 – Lig listesi, detayı ve yönetimi, P-8.3 – katılma, üye çıkarma, ayrılma, P-8.4 – sıralama
package com.muhammedsabri.controller.impl;

import java.util.List;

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

import com.muhammedsabri.controller.ILeagueController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoLeague;
import com.muhammedsabri.dto.DtoLeagueCreateIU;
import com.muhammedsabri.dto.DtoLeagueJoinIU;
import com.muhammedsabri.dto.DtoLeagueQueryIU;
import com.muhammedsabri.dto.DtoLeagueRank;
import com.muhammedsabri.dto.DtoLeagueSummary;
import com.muhammedsabri.dto.DtoLeagueUpdateIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.model.User;
import com.muhammedsabri.service.ILeagueService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// Yetki kodu "lig yönetebilir mi" sorusudur, "bu ligin OWNER'ı mı" sorusu serviste denetlenir.
@RestController
@RequestMapping("/api/v1/leagues")
@RequiredArgsConstructor
public class LeagueControllerImpl extends RestBaseController implements ILeagueController {

	private final ILeagueService leagueService;

	@Override
	@GetMapping
	@PreAuthorize("hasAuthority('LEAGUE_READ')")
	public RootEntity<DtoPage<DtoLeagueSummary>> list(@Valid @ParameterObject DtoLeagueQueryIU query,
			@Valid @ParameterObject DtoPageIU page, @AuthenticationPrincipal User currentUser) {
		return ok(leagueService.list(currentUser.getId(), query, page));
	}

	@Override
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('LEAGUE_READ')")
	public RootEntity<DtoLeague> get(@PathVariable Long id, @AuthenticationPrincipal User currentUser) {
		return ok(leagueService.get(currentUser.getId(), id));
	}

	@Override
	@PostMapping
	@PreAuthorize("hasAuthority('LEAGUE_CREATE')")
	public RootEntity<DtoLeague> create(@Valid @RequestBody DtoLeagueCreateIU request,
			@AuthenticationPrincipal User currentUser) {
		return ok(leagueService.create(currentUser.getId(), request));
	}

	@Override
	@PutMapping("/{id}")
	@PreAuthorize("hasAuthority('LEAGUE_CREATE')")
	public RootEntity<DtoLeague> update(@PathVariable Long id, @Valid @RequestBody DtoLeagueUpdateIU request,
			@AuthenticationPrincipal User currentUser) {
		return ok(leagueService.update(currentUser.getId(), id, request));
	}

	@Override
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('LEAGUE_CREATE')")
	public RootEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal User currentUser) {
		leagueService.delete(currentUser.getId(), id);
		return ok(null);
	}

	@Override
	@PostMapping("/join")
	@PreAuthorize("hasAuthority('LEAGUE_JOIN')")
	public RootEntity<DtoLeague> join(@Valid @RequestBody DtoLeagueJoinIU request,
			@AuthenticationPrincipal User currentUser) {
		return ok(leagueService.join(currentUser.getId(), request));
	}

	@Override
	@DeleteMapping("/{id}/members/{userId}")
	@PreAuthorize("hasAuthority('LEAGUE_CREATE')")
	public RootEntity<Void> removeMember(@PathVariable Long id, @PathVariable Long userId,
			@AuthenticationPrincipal User currentUser) {
		leagueService.removeMember(currentUser.getId(), id, userId);
		return ok(null);
	}

	@Override
	@PostMapping("/{id}/leave")
	@PreAuthorize("hasAuthority('LEAGUE_JOIN')")
	public RootEntity<Void> leave(@PathVariable Long id, @AuthenticationPrincipal User currentUser) {
		leagueService.leave(currentUser.getId(), id);
		return ok(null);
	}

	@Override
	@GetMapping("/{id}/ranking")
	@PreAuthorize("hasAuthority('LEAGUE_READ')")
	public RootEntity<List<DtoLeagueRank>> ranking(@PathVariable Long id) {
		return ok(leagueService.ranking(id));
	}
}
