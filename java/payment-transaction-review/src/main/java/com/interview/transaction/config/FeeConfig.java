package com.interview.transaction.config;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Fee configuration (defect 33, full fix). The default rate and fixed fee come from
 * app.fee.rate and app.fee.fixed. Per-merchant and per-currency overrides live in
 * app.fee.merchant-overrides, app.fee.currency-overrides and
 * app.fee.merchant-currency-overrides (keyed "merchant-a_EUR"), for example:
 *
 *   app.fee.merchant-overrides.merchant-a.rate=0.025
 *   app.fee.currency-overrides.JPY.fixed=50
 *   app.fee.merchant-currency-overrides.merchant-a_EUR.rate=0.02
 *
 * The merchant-and-currency entry is the most specific and wins first.
 *
 * An override may set rate, fixed, or both; a missing field falls back to the next
 * less specific entry and finally to the default.
 */
@ConfigurationProperties(prefix = "app.fee")
public class FeeConfig {

  private BigDecimal rate = new BigDecimal("0.029");
  private BigDecimal fixed = new BigDecimal("0.30");
  private Map<String, Override> merchantOverrides = new LinkedHashMap<>();
  private Map<String, Override> currencyOverrides = new LinkedHashMap<>();
  private Map<String, Override> merchantCurrencyOverrides = new LinkedHashMap<>();

  public record Override(BigDecimal rate, BigDecimal fixed) {
  }

  /** The rate that applies to this merchant and currency. */
  public BigDecimal rateFor(String merchantId, String currency) {
    Override o = mostSpecific(merchantId, currency);
    if (o != null && o.rate() != null) {
      return o.rate();
    }
    Override merchant = lookup(merchantOverrides, merchantId);
    if (merchant != null && merchant.rate() != null) {
      return merchant.rate();
    }
    Override curr = lookup(currencyOverrides, currency);
    if (curr != null && curr.rate() != null) {
      return curr.rate();
    }
    return rate;
  }

  /** The fixed fee that applies to this merchant and currency. */
  public BigDecimal fixedFor(String merchantId, String currency) {
    Override o = mostSpecific(merchantId, currency);
    if (o != null && o.fixed() != null) {
      return o.fixed();
    }
    Override merchant = lookup(merchantOverrides, merchantId);
    if (merchant != null && merchant.fixed() != null) {
      return merchant.fixed();
    }
    Override curr = lookup(currencyOverrides, currency);
    if (curr != null && curr.fixed() != null) {
      return curr.fixed();
    }
    return fixed;
  }

  public BigDecimal feeFor(String merchantId, String currency, BigDecimal amount) {
    return amount.multiply(rateFor(merchantId, currency)).add(fixedFor(merchantId, currency));
  }

  private Override mostSpecific(String merchantId, String currency) {
    if (merchantId == null || currency == null) {
      return null;
    }
    return lookup(merchantCurrencyOverrides, merchantId + "_" + currency);
  }

  private static Override lookup(Map<String, Override> map, String key) {
    if (key == null) {
      return null;
    }
    Override exact = map.get(key);
    if (exact != null) {
      return exact;
    }
    // Property sources do not guarantee key case; fall back to a case-insensitive scan.
    for (Map.Entry<String, Override> e : map.entrySet()) {
      if (e.getKey().equalsIgnoreCase(key)) {
        return e.getValue();
      }
    }
    return null;
  }

  public BigDecimal getRate() { return rate; }
  public void setRate(BigDecimal rate) { this.rate = rate; }
  public BigDecimal getFixed() { return fixed; }
  public void setFixed(BigDecimal fixed) { this.fixed = fixed; }
  public Map<String, Override> getMerchantOverrides() { return merchantOverrides; }
  public void setMerchantOverrides(Map<String, Override> m) { this.merchantOverrides = m; }
  public Map<String, Override> getCurrencyOverrides() { return currencyOverrides; }
  public void setCurrencyOverrides(Map<String, Override> c) { this.currencyOverrides = c; }
  public Map<String, Override> getMerchantCurrencyOverrides() { return merchantCurrencyOverrides; }
  public void setMerchantCurrencyOverrides(Map<String, Override> mc) {
    this.merchantCurrencyOverrides = mc;
  }
}
