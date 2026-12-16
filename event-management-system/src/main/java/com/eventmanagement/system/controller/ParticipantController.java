
package com.eventmanagement.system.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/participant")
public class ParticipantController {

    @GetMapping("/test")
    public String testParticipantAccess() {
        return "Participant access successful!";
    }
}
