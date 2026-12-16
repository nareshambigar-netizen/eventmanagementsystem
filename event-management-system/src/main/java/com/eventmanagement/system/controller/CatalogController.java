package com.eventmanagement.system.controller;

import com.eventmanagement.system.entity.EventCategory;
import com.eventmanagement.system.entity.Organizer;
import com.eventmanagement.system.service.CatalogService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/api/event-categories")
    public List<EventCategory> getCategories() {
        return catalogService.getCategories();
    }

    @GetMapping("/api/admin/catalog/organizers")
    public List<Organizer> getOrganizers() {
        return catalogService.getOrganizers();
    }

    @PostMapping("/api/admin/catalog/categories")
    public EventCategory createCategory(@RequestBody CategoryRequest request) {
        return catalogService.saveCategory(null, request.getCategoryName(), request.getDescription());
    }

    @PutMapping("/api/admin/catalog/categories/{id}")
    public EventCategory updateCategory(@PathVariable Long id, @RequestBody CategoryRequest request) {
        return catalogService.saveCategory(id, request.getCategoryName(), request.getDescription());
    }

    @PostMapping("/api/admin/catalog/categories/{id}/active")
    public EventCategory setCategoryActive(@PathVariable Long id, @RequestBody java.util.Map<String, Boolean> body) {
        return catalogService.setCategoryActive(id, body.get("active") == null || body.get("active"));
    }

    @DeleteMapping("/api/admin/catalog/categories/{id}")
    public void deleteCategory(@PathVariable Long id) {
        catalogService.deleteCategory(id);
    }

    @PostMapping("/api/admin/catalog/organizers")
    public Organizer createOrganizer(@RequestBody CatalogService.OrganizerRequest request) {
        return catalogService.saveOrganizer(null, request);
    }

    @PutMapping("/api/admin/catalog/organizers/{id}")
    public Organizer updateOrganizer(@PathVariable Long id, @RequestBody CatalogService.OrganizerRequest request) {
        return catalogService.saveOrganizer(id, request);
    }

    @DeleteMapping("/api/admin/catalog/organizers/{id}")
    public void deleteOrganizer(@PathVariable Long id) {
        catalogService.deleteOrganizer(id);
    }

    public static class CategoryRequest {
        private String categoryName;
        private String description;
        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String value) { categoryName = value; }
        public String getDescription() { return description; }
        public void setDescription(String value) { description = value; }
    }
}
