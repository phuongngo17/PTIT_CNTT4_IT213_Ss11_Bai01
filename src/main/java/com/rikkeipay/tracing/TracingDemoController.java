package com.rikkeipay.tracing;

import io.micrometer.observation.annotation.Observed;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/demo")
public class TracingDemoController {

    @Observed(name = "rikkeipay.demo.transaction", contextualName = "demo-transaction")
    @GetMapping("/transaction")
    public String transaction() {
        return "RikkeiPay transaction processed with tracing enabled.";
    }
}
