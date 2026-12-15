package com.manager.events_api.domain.organization;
import org.junit.jupiter.api.Test; import org.junit.jupiter.api.extension.ExtendWith; import org.mockito.*; import org.mockito.junit.jupiter.MockitoExtension; import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.*; import static org.mockito.ArgumentMatchers.any; import static org.mockito.Mockito.*;
@ExtendWith(MockitoExtension.class) class PublicOrganizationControllerTest {
 @Mock OrganizationRepository organizations;
 @Test void normalizesAndCreatesPendingRequest(){var controller=new PublicOrganizationController(organizations);var response=controller.register(new PublicOrganizationController.Request(" Acme "," Marina "," MARINA@EXAMPLE.COM "));assertEquals(HttpStatus.ACCEPTED,response.getStatusCode());ArgumentCaptor<Organization> c=ArgumentCaptor.forClass(Organization.class);verify(organizations).save(c.capture());assertEquals(OrganizationStatus.PENDING,c.getValue().getStatus());assertEquals("Acme",c.getValue().getName());assertEquals("marina@example.com",c.getValue().getContactEmail());}
 @Test void duplicatePendingEmailIsAcceptedWithoutAnotherRow(){when(organizations.existsByStatusAndContactEmail(OrganizationStatus.PENDING,"marina@example.com")).thenReturn(true);var response=new PublicOrganizationController(organizations).register(new PublicOrganizationController.Request("Acme","Marina","marina@example.com"));assertEquals(HttpStatus.ACCEPTED,response.getStatusCode());verify(organizations,never()).save(any());}
}
