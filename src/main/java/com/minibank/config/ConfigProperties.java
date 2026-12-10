package com.minibank.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@ConfigurationProperties(prefix = "minibank")
public class ConfigProperties {
    private BigDecimal thresholdBigTransfer;

    public BigDecimal getThresholdBigTransfer() {
        return thresholdBigTransfer;
    }

    public void setThresholdBigTransfer(BigDecimal thresholdBigTransfer) {
        this.thresholdBigTransfer = thresholdBigTransfer;
    }
}
