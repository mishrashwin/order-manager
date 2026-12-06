package com.example.ordermanager.client.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.ordermanager.client.entity.Client;
import com.example.ordermanager.client.service.ClientService;
import com.example.ordermanager.utils.PasswordVerificationService;
import com.example.ordermanager.utils.SecurityContextHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

@ExtendWith(MockitoExtension.class)
class ClientControllerTest {

  @Mock
  private ClientService clientService;
  @Mock
  private SecurityContextHelper securityContextHelper;
  @Mock
  private PasswordVerificationService passwordVerificationService;

  private ClientController clientController;

  @BeforeEach
  void setUp() {
    clientController =
        new ClientController(clientService, securityContextHelper, passwordVerificationService);
  }

  /** Preserves the edit form for an owned Client and uses the company-scoped lookup. */
  @Test
  void editClient_ownedRecordUsesTenantScopedLookupAndKeepsEditForm() {
    Client client = new Client();
    client.setId(11L);
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(7L);
    when(clientService.getClientByIdAndCompanyId(11L, 7L)).thenReturn(client);
    Model model = new ConcurrentModel();

    String view = clientController.editClient(11L, "/orders", model);

    assertThat(view).isEqualTo("clients/form");
    assertThat(model.getAttribute("client")).isSameAs(client);
    assertThat(model.getAttribute("returnTo")).isEqualTo("/orders");
    verify(clientService).getClientByIdAndCompanyId(11L, 7L);
  }

  /** Redirects foreign Client IDs without placing their data in the form model. */
  @Test
  void editClient_foreignRecordRedirectsWithoutRenderingRecord() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(7L);
    when(clientService.getClientByIdAndCompanyId(22L, 7L)).thenReturn(null);
    Model model = new ConcurrentModel();

    String view = clientController.editClient(22L, null, model);

    assertThat(view).isEqualTo("redirect:/clients");
    assertThat(model.getAttribute("client")).isNull();
  }

  @Test
  void saveClient_addSuccess_redirectsToClientListWithMessage() {
    Client client = new Client();
    client.setName("Acme");
    Model model = new ConcurrentModel();
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(7L);

    String view = clientController.saveClient(client, null, model, redirectAttributes);

    assertThat(view).isEqualTo("redirect:/clients");
    assertThat(redirectAttributes.getFlashAttributes().get("success"))
        .isEqualTo("Client added successfully");
    verify(clientService).saveClientWithCompany(client, 7L);
  }

  @Test
  void saveClient_updateSuccess_redirectsToClientListWithMessage() {
    Client client = new Client();
    client.setId(9L);
    client.setName("Acme");
    Model model = new ConcurrentModel();
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(7L);

    String view = clientController.saveClient(client, null, model, redirectAttributes);

    assertThat(view).isEqualTo("redirect:/clients");
    assertThat(redirectAttributes.getFlashAttributes().get("success"))
        .isEqualTo("Client updated successfully");
    verify(clientService).saveClientWithCompany(client, 7L);
  }

  @Test
  void saveClient_phoneValidationFailure_returnsFormWithInlinePhoneError() {
    Client client = new Client();
    client.setPhone("+9777894561230");
    Model model = new ConcurrentModel();
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(7L);
    doThrow(new IllegalArgumentException(
        "Client Phone No is invalid. Use country code + mobile number.")).when(clientService)
        .saveClientWithCompany(client, 7L);

    String view = clientController.saveClient(client, "/orders/new", model, redirectAttributes);

    assertThat(view).isEqualTo("clients/form");
    assertThat(model.getAttribute("error"))
        .isEqualTo("Client Phone No is invalid. Use country code + mobile number.");
    assertThat(model.getAttribute("phoneError"))
        .isEqualTo("Client Phone No is invalid. Use country code + mobile number.");
    assertThat(model.getAttribute("client")).isEqualTo(client);
    assertThat(model.getAttribute("returnTo")).isEqualTo("/orders/new");
  }

  @Test
  void saveClient_withAllowedReturnTo_redirectsToOrderFlow() {
    Client client = new Client();
    client.setName("Acme");
    Model model = new ConcurrentModel();
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(7L);

    String view = clientController.saveClient(client, "/orders/new", model, redirectAttributes);

    assertThat(view).isEqualTo("redirect:/orders/new");
    verify(clientService).saveClientWithCompany(client, 7L);
  }

  @Test
  void saveClient_withInvalidReturnTo_fallsBackToClientList() {
    Client client = new Client();
    client.setName("Acme");
    Model model = new ConcurrentModel();
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(7L);

    String view = clientController.saveClient(client, "https://evil.example/redirect", model,
        redirectAttributes);

    assertThat(view).isEqualTo("redirect:/clients");
    verify(clientService).saveClientWithCompany(client, 7L);
  }

  @Test
  void saveClient_withDuplicateCommaJoinedReturnTo_redirectsToSingleOrderPath() {
    Client client = new Client();
    client.setName("Acme");
    Model model = new ConcurrentModel();
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(7L);

    String view =
        clientController.saveClient(client, "/orders/new,/orders/new", model, redirectAttributes);

    assertThat(view).isEqualTo("redirect:/orders/new");
    verify(clientService).saveClientWithCompany(client, 7L);
  }
}


