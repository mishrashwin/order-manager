package com.example.ordermanager.client.service;

import com.example.ordermanager.client.entity.Client;
import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.company.service.CompanyService;
import com.example.ordermanager.client.exception.ClientHasActiveOrdersException;
import com.example.ordermanager.client.repository.ClientRepository;
import com.example.ordermanager.order.repository.OrderRepository;
import com.example.ordermanager.utils.Helper;
import com.example.ordermanager.utils.PhoneNumberUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ClientService {

  private final ClientRepository clientRepository;
  private final OrderRepository orderRepository;
  private final CompanyService companyService;
  private final Helper helper;

  public ClientService(ClientRepository clientRepository, OrderRepository orderRepository,
      CompanyService companyService, Helper helper) {
    this.clientRepository = clientRepository;
    this.orderRepository = orderRepository;
    this.companyService = companyService;
    this.helper = helper;
  }

  public List<Client> getClientsByCompanyId(Long companyId) {
    return clientRepository.findByCompanyId(companyId);
  }

  public Page<Client> getClientsByCompanyId(Long companyId, Pageable pageable) {
    return clientRepository.findByCompanyId(companyId, pageable);
  }

  public Page<Client> searchClients(Long companyId, String search, Pageable pageable) {
    if (search == null || search.trim().isEmpty()) {
      return clientRepository.findByCompanyId(companyId, pageable);
    }
    return clientRepository.findByCompanyIdAndNameContainingIgnoreCase(companyId, search, pageable);
  }

  public Client getClientById(Long id) {
    return clientRepository.findById(id).orElse(null);
  }

  /** Finds a Client only when it belongs to the authenticated Company's records. */
  public Client getClientByIdAndCompanyId(Long id, Long companyId) {
    return clientRepository.findByIdAndCompanyId(id, companyId).orElse(null);
  }

  public void saveClientWithCompany(Client client, Long companyId) {
    Company company =
        companyService.getCompanyById(companyId).orElseThrow(() -> new IllegalArgumentException(
            "Company not found. Cannot create client without a company."));

    // Updates apply form fields to a record already proven to belong to this Company.
    Client target = client;
    if (client.getId() != null) {
      target = clientRepository.findByIdAndCompanyId(client.getId(), companyId).orElseThrow(
          () -> new IllegalArgumentException("Client is not available for this company."));
    }

    String normalizedPhone =
        PhoneNumberUtils.normalizeOptionalInternational(client.getPhone(), "Client Phone No");

    if (client.getId() != null) {
      target.setName(client.getName());
      target.setContactPerson(client.getContactPerson());
      target.setEmail(client.getEmail());
      target.setPhone(client.getPhone());
      target.setAddress(client.getAddress());
    } else {
      target.setCompany(company);
    }

    if (target.getName() != null) {
      target.setName(target.getName().toUpperCase());
    }
    if (target.getContactPerson() != null) {
      target.setContactPerson(helper.toTitleCase(target.getContactPerson()));
    }

    target.setPhone(normalizedPhone);

    clientRepository.save(target);
  }

  public void deleteClient(Long id) {
    long orderCount = orderRepository.countByClientId(id);

    if (orderCount > 0) {
      throw new ClientHasActiveOrdersException(id, orderCount);
    }

    clientRepository.deleteById(id);
  }
}
