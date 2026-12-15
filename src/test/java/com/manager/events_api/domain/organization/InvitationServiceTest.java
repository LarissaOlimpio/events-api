package com.manager.events_api.domain.organization;

import com.manager.events_api.domain.user.*;
import com.manager.events_api.infra.email.EmailSender;
import com.manager.events_api.infra.security.TokenService;
import com.manager.events_api.support.TestFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.*; import java.util.*; import java.nio.charset.StandardCharsets; import java.security.*;
import static org.junit.jupiter.api.Assertions.*; import static org.mockito.ArgumentMatchers.*; import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class) class InvitationServiceTest {
 @Mock OrganizationInvitationRepository invitations; @Mock UserRepository users; @Mock PasswordEncoder encoder; @Mock EmailSender mail;
 @Test void acceptanceCreatesOrganizerAndConsumesInvitation() throws Exception {
  Clock clock=Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"),ZoneOffset.UTC); Organization org=TestFixtures.organization(OrganizationStatus.APPROVED);
  OrganizationInvitation invitation=new OrganizationInvitation(org,"Marina","marina@example.com",hash("raw-token"),OffsetDateTime.now(clock).plusHours(72),OffsetDateTime.now(clock));
  when(invitations.findByTokenHash(hash("raw-token"))).thenReturn(Optional.of(invitation)); when(users.existsByEmailIgnoreCase("marina@example.com")).thenReturn(false); when(encoder.encode("Senha@123")).thenReturn("encoded"); when(users.save(any(User.class))).thenAnswer(call->call.getArgument(0));
  var service=new InvitationService(invitations,users,encoder,mail,new TokenService("test-secret-with-more-than-32-characters-0123456789",2),clock,72,"http://localhost:5173");
  var result=service.accept("raw-token","Senha@123");
  assertEquals(Role.ORGANIZER,result.user().getRole()); assertSame(org,result.user().getOrganization()); assertEquals("encoded",result.user().getPassword()); assertNotNull(invitation.getAcceptedAt()); assertNotNull(result.token());
 }
 private static String hash(String value)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}
}
