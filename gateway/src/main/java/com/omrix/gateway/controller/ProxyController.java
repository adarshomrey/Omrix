package com.omrix.gateway.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class ProxyController {

    @PostMapping("/proxy")
    public Map<String, Object> proxy(@RequestBody Map<String, Object> body) {
        return body;
    }
}