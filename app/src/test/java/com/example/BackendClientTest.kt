package com.example

import com.example.billing.BackendClient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendClientTest {
  @Test
  fun isConfigured_requiresHttpsBackend() {
    assertFalse(BackendClient("").isConfigured)
    assertFalse(BackendClient("   ").isConfigured)
    assertFalse(BackendClient("http://karobarpay.whishpertales.store").isConfigured)
    assertTrue(BackendClient("https://karobarpay.whishpertales.store").isConfigured)
    assertTrue(BackendClient("  HTTPS://karobarpay.whishpertales.store/  ").isConfigured)
  }
}
