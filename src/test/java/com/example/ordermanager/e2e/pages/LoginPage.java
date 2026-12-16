package com.example.ordermanager.e2e.pages;

import com.microsoft.playwright.Page;

/** Encapsulates the visible login form without relying on incidental layout selectors. */
public class LoginPage {

  private final Page page;

  /** Creates a page object bound to the browser page for the current test. */
  public LoginPage(Page page) {
    this.page = page;
  }

  /** Opens the application's login route. */
  public void open(String baseUrl) {
    page.navigate(baseUrl + "/login");
  }

  /** Submits credentials through the real CSRF-protected login form. */
  public void login(String username, String password) {
    page.getByPlaceholder("Username").fill(username);
    page.getByPlaceholder("Password").fill(password);
    page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
        new Page.GetByRoleOptions().setName("Log In")).click();
  }
}
