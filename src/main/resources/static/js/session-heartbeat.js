(function () {
  'use strict';

  const script = document.currentScript;
  const intervalMs = Number(script && script.dataset.intervalMs) || 300000;
  const activeWindowMs = Number(script && script.dataset.activeWindowMs) || 600000;
  const requestTimeoutMs = Number(script && script.dataset.requestTimeoutMs) || 15000;
  const retryBaseDelayMs = Number(script && script.dataset.retryBaseMs) || 1000;
  const maxRetries = Number(script && script.dataset.maxRetries) || 3;
  const endpoint = new URL('/session/heartbeat', window.location.origin);
  let lastActivity = 0;
  let lastHeartbeat = Date.now();
  let inFlight = false;
  let stopped = false;
  let intervalHandle = null;
  let retryHandle = null;
  let activeController = null;
  let expirationNoticeShown = false;
  let retryCount = 0;

  function visibleAndFocused() {
    return document.visibilityState === 'visible' && document.hasFocus();
  }

  function stopHeartbeat() {
    if (stopped) return;
    stopped = true;
    if (intervalHandle !== null) {
      window.clearInterval(intervalHandle);
      intervalHandle = null;
    }
    if (retryHandle !== null) {
      window.clearTimeout(retryHandle);
      retryHandle = null;
    }
    if (activeController !== null) activeController.abort();
  }

  function scheduleRetry() {
    if (stopped || retryHandle !== null || retryCount >= maxRetries) return;
    retryCount += 1;
    const delayMs = retryBaseDelayMs * Math.pow(2, retryCount - 1);
    retryHandle = window.setTimeout(function () {
      retryHandle = null;
      requestHeartbeatIfDue(true);
    }, delayMs);
  }

  function requestHeartbeatIfDue(isRetry) {
    const now = Date.now();
    const active = lastActivity > 0 && now - lastActivity <= activeWindowMs;
    if (stopped || inFlight || retryHandle !== null || !visibleAndFocused() || !active) return;
    if (!isRetry && now - lastHeartbeat < intervalMs) return;
    if (!isRetry) retryCount = 0;

    const controller = new AbortController();
    inFlight = true;
    lastHeartbeat = now;
    activeController = controller;
    const timeoutHandle = window.setTimeout(function () {
      controller.abort();
    }, requestTimeoutMs);

    Promise.resolve().then(function () {
      return fetch(endpoint, {
        method: 'GET',
        credentials: 'same-origin',
        cache: 'no-store',
        headers: { Accept: 'application/json' },
        signal: controller.signal
      });
    }).then(function (response) {
      if (stopped) return;
      if (response.status === 401) {
        stopHeartbeat();
        hideExpiredNavbarControls();
        showExpirationNotice();
      } else if (response.ok) {
        retryCount = 0;
      } else {
        scheduleRetry();
      }
    }).catch(function () {
      // Network failures and request timeouts are transient; only HTTP 401 confirms expiry.
      if (!stopped) scheduleRetry();
    }).finally(function () {
      window.clearTimeout(timeoutHandle);
      if (activeController === controller) activeController = null;
      inFlight = false;
    });
  }

  function hideExpiredNavbarControls() {
    ['#navbar-user-greeting', '#navbar-logout'].forEach(function (selector) {
      const control = document.querySelector(selector);
      if (control) control.hidden = true;
    });
  }

  function showExpirationNotice() {
    if (expirationNoticeShown || document.getElementById('session-expired-notice')) return;
    expirationNoticeShown = true;
    const notice = document.createElement('div');
    notice.id = 'session-expired-notice';
    notice.className = 'alert alert-warning position-fixed top-0 start-50 translate-middle-x mt-3 shadow';
    notice.setAttribute('role', 'alert');
    notice.setAttribute('aria-live', 'assertive');
    notice.style.zIndex = '2000';
    const message = document.createElement('p');
    message.className = 'mb-2';
    message.textContent = 'Your sign-in session has expired. Values entered on this page remain visible. Sign in again to continue; navigating away may lose unsaved form data.';
    const signIn = document.createElement('a');
    signIn.className = 'btn btn-sm btn-outline-dark';
    signIn.href = '/login';
    signIn.textContent = 'Sign in';
    notice.append(message, signIn);
    document.body.appendChild(notice);
  }

  function noteActivity() {
    lastActivity = Date.now();
    requestHeartbeatIfDue();
  }

  ['pointerdown', 'pointermove', 'keydown', 'scroll', 'touchstart', 'input', 'change']
    .forEach(function (eventName) {
      document.addEventListener(eventName, noteActivity, { passive: true });
    });

  function resumeIfActive() {
    if (visibleAndFocused()) {
      lastActivity = Date.now();
      requestHeartbeatIfDue();
    }
  }

  document.addEventListener('visibilitychange', resumeIfActive);
  window.addEventListener('focus', resumeIfActive);
  window.addEventListener('pageshow', function (event) {
    if (event.persisted) resumeIfActive();
  });
  window.addEventListener('pagehide', function (event) {
    if (!event.persisted) stopHeartbeat();
  });
  document.querySelectorAll('form[action$="/logout"]').forEach(function (form) {
    form.addEventListener('submit', stopHeartbeat, { once: true });
  });

  intervalHandle = window.setInterval(function () { requestHeartbeatIfDue(false); }, intervalMs);
})();
