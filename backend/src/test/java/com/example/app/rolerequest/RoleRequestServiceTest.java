package com.example.app.rolerequest;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.user.Role;
import com.example.app.user.RoleRepository;
import com.example.app.user.User;
import com.example.app.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RoleRequestServiceTest {

    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);
    private static final CurrentUser ADMIN = new CurrentUser(1L, "Admin", "admin", "admin@example.com", Role.ADMINISTRATOR);

    private RoleRequestRepository requests;
    private UserRepository users;
    private RoleRepository roles;
    private RoleRequestService service;
    private User player;
    private User admin;
    private final Role organizer = new Role(Role.ORGANIZER);

    @BeforeEach
    void setUp() {
        requests = mock(RoleRequestRepository.class);
        users = mock(UserRepository.class);
        roles = mock(RoleRepository.class);
        service = new RoleRequestService(requests, users, roles);

        player = new User("Player One", "player1", "p1@example.com", "hash", new Role(Role.PARTICIPANT));
        admin = new User("Admin", "admin", "admin@example.com", "hash", new Role(Role.ADMINISTRATOR));
        when(users.findWithRoleByIdForUpdate(3L)).thenReturn(Optional.of(player));
        when(users.getReferenceById(1L)).thenReturn(admin);
        when(roles.findByName(Role.ORGANIZER)).thenReturn(Optional.of(organizer));
        when(requests.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private static void assertFailure(FieldErrorsException e, HttpStatus status, String message) {
        assertEquals(status, e.getStatus());
        assertEquals(Map.of("form", message), e.getErrors());
    }

    private RoleRequest pendingRequest() {
        RoleRequest request = new RoleRequest(player, OffsetDateTime.now().minusHours(1));
        when(requests.findByIdForUpdate(7L)).thenReturn(Optional.of(request));
        return request;
    }

    @Test
    void participantSubmitsRequest() {
        RoleRequestResponse response = service.submit(PARTICIPANT);

        assertEquals(RoleRequest.PENDING, response.status());
        assertEquals("Player One", response.userName());
        verify(requests).save(any(RoleRequest.class));
    }

    @Test
    void secondRequestWhilePendingIsRefused() {
        when(requests.existsByUserIdAndStatus(any(), eq(RoleRequest.PENDING))).thenReturn(true);

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.submit(PARTICIPANT));

        assertFailure(e, HttpStatus.CONFLICT, RoleRequestService.ALREADY_PENDING);
        verify(requests, never()).save(any());
    }

    @Test
    void onlyParticipantMaySubmit() {
        player.setRole(organizer);

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.submit(PARTICIPANT));

        assertFailure(e, HttpStatus.CONFLICT, RoleRequestService.NOT_PARTICIPANT);
    }

    @Test
    void approvalGivesOrganizerRole() {
        RoleRequest request = pendingRequest();

        RoleRequestResponse response = service.approve(7L, ADMIN);

        assertSame(organizer, player.getRole());
        assertEquals(RoleRequest.APPROVED, request.getStatus());
        assertSame(admin, request.getProcessedBy());
        assertNotNull(request.getProcessedAt());
        assertEquals(Role.ORGANIZER, response.userRole());
        assertEquals("Admin", response.processedBy());
    }

    @Test
    void rejectionKeepsParticipantRole() {
        RoleRequest request = pendingRequest();

        service.reject(7L, ADMIN);

        assertEquals(Role.PARTICIPANT, player.getRole().getName());
        assertEquals(RoleRequest.REJECTED, request.getStatus());
        assertSame(admin, request.getProcessedBy());
    }

    @Test
    void decidedRequestCannotBeDecidedAgain() {
        RoleRequest request = pendingRequest();
        request.decide(RoleRequest.REJECTED, admin, OffsetDateTime.now());

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.approve(7L, ADMIN));

        assertFailure(e, HttpStatus.CONFLICT, RoleRequestService.ALREADY_DECIDED);
        assertEquals(Role.PARTICIPANT, player.getRole().getName());
    }

    @Test
    void approvalDoesNotChangeRoleOfUserWhoIsNoLongerParticipant() {
        pendingRequest();
        Role administrator = new Role(Role.ADMINISTRATOR);
        player.setRole(administrator);

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.approve(7L, ADMIN));

        assertFailure(e, HttpStatus.CONFLICT, RoleRequestService.NO_LONGER_PARTICIPANT);
        assertSame(administrator, player.getRole());
    }

    @Test
    void missingRequestIsNotFound() {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.reject(99L, ADMIN));

        assertFailure(e, HttpStatus.NOT_FOUND, RoleRequestService.REQUEST_NOT_FOUND);
    }
}
