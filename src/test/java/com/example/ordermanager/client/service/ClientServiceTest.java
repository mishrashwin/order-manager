package com.example.ordermanager.client.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.ordermanager.client.entity.Client;
import com.example.ordermanager.client.repository.ClientRepository;
import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.company.service.CompanyService;
import com.example.ordermanager.order.repository.OrderRepository;
import com.example.ordermanager.utils.Helper;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ClientServiceTest {

  @Mock
  private ClientRepository clientRepository;
  @Mock
  private OrderRepository orderRepository;
  @Mock
  private CompanyService companyService;

  private ClientService clientService;

  @BeforeEach
  void setUp() {
    clientService =
        new ClientService(clientRepository, orderRepository, companyService, new Helper());
  }

  @Test
  void saveClientWithCompany_normalizesPhoneAndFormatsNames() {
    Company company = new Company();
    company.setId(9L);

    Client client = new Client();
    client.setName("acme retail");
    client.setContactPerson("john DOE");
    client.setPhone("+91 98765 43210");

    when(companyService.getCompanyById(9L)).thenReturn(Optional.of(company));
    when(clientRepository.save(any(Client.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    clientService.saveClientWithCompany(client, 9L);

    assertThat(client.getName()).isEqualTo("ACME RETAIL");
    assertThat(client.getContactPerson()).isEqualTo("John Doe");
    assertThat(client.getPhone()).isEqualTo("919876543210");
    assertThat(client.getCompany().getId()).isEqualTo(9L);
  }

  @Test
  void saveClientWithCompany_rejectsInvalidInternationalPhone() {
    Company company = new Company();
    company.setId(9L);

    Client client = new Client();
    client.setName("acme retail");
    client.setPhone("12345");

    when(companyService.getCompanyById(9L)).thenReturn(Optional.of(company));

    assertThatThrownBy(() -> clientService.saveClientWithCompany(client, 9L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Client Phone No is invalid. Please provide valid mobile number.");

    verify(clientRepository, never()).save(any(Client.class));
  }

  /** Updates an owned Client while retaining its server-managed company relationship. */
  @Test
  void saveClientWithCompany_updatesOwnedClient() {
    Company company = new Company();
    company.setId(9L);
    Client owned = new Client("Old Name", "Old Person", "old@example.com", "919876543210", "Old");
    owned.setId(12L);
    owned.setCompany(company);
    Client form = new Client("new name", "jane DOE", "new@example.com", "+91 98765 43210", "New");
    form.setId(12L);
    form.setCompany(new Company());
    when(companyService.getCompanyById(9L)).thenReturn(Optional.of(company));
    when(clientRepository.findByIdAndCompanyId(12L, 9L)).thenReturn(Optional.of(owned));

    clientService.saveClientWithCompany(form, 9L);

    verify(clientRepository).save(owned);
    assertThat(owned.getName()).isEqualTo("NEW NAME");
    assertThat(owned.getContactPerson()).isEqualTo("Jane Doe");
    assertThat(owned.getCompany()).isSameAs(company);
  }

  /** Rejects foreign or missing Client IDs without attempting persistence. */
  @Test
  void saveClientWithCompany_rejectsForeignAndMissingClientIds() {
    Company company = new Company();
    Client foreignForm = new Client("Attacker", null, null, null, null);
    foreignForm.setId(22L);
    when(companyService.getCompanyById(9L)).thenReturn(Optional.of(company));
    when(clientRepository.findByIdAndCompanyId(22L, 9L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> clientService.saveClientWithCompany(foreignForm, 9L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Client is not available for this company.");
    verify(clientRepository, never()).save(any(Client.class));
    assertThat(foreignForm.getName()).isEqualTo("Attacker");
    assertThat(foreignForm.getCompany()).isNull();

    Client missingForm = new Client();
    missingForm.setId(23L);
    when(clientRepository.findByIdAndCompanyId(23L, 9L)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> clientService.saveClientWithCompany(missingForm, 9L))
        .isInstanceOf(IllegalArgumentException.class);
    verify(clientRepository, never()).save(any(Client.class));
  }

  /** Leaves the loaded Client unchanged when submitted phone validation rejects an update. */
  @Test
  void saveClientWithCompany_invalidUpdatePhoneLeavesOwnedClientUnchanged() {
    Company company = new Company();
    company.setId(9L);
    Client owned = new Client("Owned Client", "Original Person", "original@example.com",
        "919876543210", "Original Address");
    owned.setId(31L);
    owned.setCompany(company);
    Client form = new Client("Changed Client", "Changed Person", "changed@example.com", "bad",
        "Changed Address");
    form.setId(31L);
    when(companyService.getCompanyById(9L)).thenReturn(Optional.of(company));
    when(clientRepository.findByIdAndCompanyId(31L, 9L)).thenReturn(Optional.of(owned));

    assertThatThrownBy(() -> clientService.saveClientWithCompany(form, 9L))
        .isInstanceOf(IllegalArgumentException.class);

    assertThat(owned.getName()).isEqualTo("Owned Client");
    assertThat(owned.getContactPerson()).isEqualTo("Original Person");
    assertThat(owned.getEmail()).isEqualTo("original@example.com");
    assertThat(owned.getPhone()).isEqualTo("919876543210");
    assertThat(owned.getAddress()).isEqualTo("Original Address");
    assertThat(owned.getCompany()).isSameAs(company);
    verify(clientRepository, never()).save(any(Client.class));
  }

  /** Returns an owned Client through the company-scoped repository method. */
  @Test
  void getClientByIdAndCompanyId_returnsOwnedClient() {
    Client client = new Client();
    when(clientRepository.findByIdAndCompanyId(12L, 9L)).thenReturn(Optional.of(client));

    assertThat(clientService.getClientByIdAndCompanyId(12L, 9L)).isSameAs(client);
  }

  /** Returns no Client when the scoped lookup does not match the current Company. */
  @Test
  void getClientByIdAndCompanyId_returnsNullForForeignClient() {
    when(clientRepository.findByIdAndCompanyId(12L, 9L)).thenReturn(Optional.empty());

    assertThat(clientService.getClientByIdAndCompanyId(12L, 9L)).isNull();
  }
}

