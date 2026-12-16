package com.eventmanagement.system.controller;

import com.eventmanagement.system.entity.College;
import com.eventmanagement.system.service.CollegeService;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
public class CollegeController {
    private final CollegeService service;
    public CollegeController(CollegeService service) { this.service = service; }

    @GetMapping("/api/colleges")
    public List<College> list(@RequestParam(required = false) String state) { return service.list(state); }

    @PostMapping("/api/admin/colleges")
    public College create(@RequestBody CollegeService.CollegeRequest request) { return service.save(null, request); }

    @PutMapping("/api/admin/colleges/{id}")
    public College update(@PathVariable Long id, @RequestBody CollegeService.CollegeRequest request) { return service.save(id, request); }

    @PostMapping("/api/admin/colleges/{id}/active")
    public College setActive(@PathVariable Long id, @RequestBody java.util.Map<String, Boolean> body) {
        return service.setActive(id, body.get("active") == null || body.get("active"));
    }

    @DeleteMapping("/api/admin/colleges/{id}")
    public void delete(@PathVariable Long id) { service.delete(id); }

    @PostMapping(value="/api/admin/colleges/import", consumes="text/csv")
    public java.util.Map<String, Integer> importCsv(@RequestBody String csv) {
        return java.util.Map.of("imported", service.importCsv(csv));
    }
}
