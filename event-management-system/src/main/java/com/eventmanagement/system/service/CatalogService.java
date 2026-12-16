package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.EventCategory;
import com.eventmanagement.system.entity.Organizer;
import com.eventmanagement.system.repository.EventCategoryRepository;
import com.eventmanagement.system.repository.EventRepository;
import com.eventmanagement.system.repository.OrganizerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class CatalogService {

    private final EventCategoryRepository categoryRepository;
    private final OrganizerRepository organizerRepository;
    private final EventRepository eventRepository;

    public CatalogService(EventCategoryRepository categoryRepository,
                          OrganizerRepository organizerRepository,
                          EventRepository eventRepository) {
        this.categoryRepository = categoryRepository;
        this.organizerRepository = organizerRepository;
        this.eventRepository = eventRepository;
    }

    @Transactional(readOnly = true)
    public List<EventCategory> getCategories() {
        return categoryRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Organizer> getOrganizers() {
        return organizerRepository.findAll();
    }

    @Transactional
    public EventCategory saveCategory(Long id, String name, String description) {
        String normalizedName = requireText(name, "Category name is required", 100);
        EventCategory category = id == null ? new EventCategory()
                : categoryRepository.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Category not found"));
        category.setCategoryName(normalizedName);
        category.setDescription(description == null ? null : description.trim());
        if (category.getCreatedAt() == null) category.setCreatedAt(LocalDateTime.now());
        if (category.getActive() == null) category.setActive(true);
        return categoryRepository.save(category);
    }

    @Transactional
    public EventCategory setCategoryActive(Long id, boolean active) {
        EventCategory category = categoryRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Category not found"));
        category.setActive(active);
        return categoryRepository.save(category);
    }

    @Transactional
    public void deleteCategory(Long id) {
        if (!categoryRepository.existsById(id)) throw new IllegalArgumentException("Category not found");
        if (eventRepository.existsByCategory_CategoryId(id)) {
            throw new IllegalArgumentException("Category is used by an event and cannot be deleted");
        }
        categoryRepository.deleteById(id);
    }

    @Transactional
    public Organizer saveOrganizer(Long id, OrganizerRequest request) {
        if (request.getEmail() != null && !request.getEmail().isBlank()
                && !request.getEmail().trim().matches("^[A-Za-z0-9._%+-]+@gmail\\.com$")) {
            throw new IllegalArgumentException("Organizer email must be a valid @gmail.com address");
        }
        if (request.getMobile() != null && !request.getMobile().isBlank()
                && !request.getMobile().trim().matches("^[6-9][0-9]{9}$")) {
            throw new IllegalArgumentException("Organizer mobile must be a valid 10-digit Indian number");
        }
        Organizer organizer = id == null ? new Organizer()
                : organizerRepository.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Organizer not found"));
        organizer.setOrganizerName(requireText(request.organizerName, "Organizer name is required", 150));
        organizer.setContactPerson(trimOrNull(request.contactPerson));
        organizer.setEmail(trimOrNull(request.email));
        organizer.setMobile(trimOrNull(request.mobile));
        organizer.setOrganizationName(trimOrNull(request.organizationName));
        organizer.setAddress(trimOrNull(request.address));
        if (organizer.getCreatedAt() == null) organizer.setCreatedAt(LocalDateTime.now());
        organizer.setUpdatedAt(LocalDateTime.now());
        return organizerRepository.save(organizer);
    }

    @Transactional
    public void deleteOrganizer(Long id) {
        if (!organizerRepository.existsById(id)) throw new IllegalArgumentException("Organizer not found");
        if (eventRepository.existsByOrganizer_OrganizerId(id)) {
            throw new IllegalArgumentException("Organizer is assigned to an event and cannot be deleted");
        }
        organizerRepository.deleteById(id);
    }

    private String requireText(String value, String message, int maxLength) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        String normalized = value.trim();
        if (normalized.length() > maxLength) throw new IllegalArgumentException(message + " (maximum " + maxLength + " characters)");
        return normalized;
    }

    private String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public static class OrganizerRequest {
        private String organizerName;
        private String contactPerson;
        private String email;
        private String mobile;
        private String organizationName;
        private String address;

        public String getOrganizerName() { return organizerName; }
        public void setOrganizerName(String value) { organizerName = value; }
        public String getContactPerson() { return contactPerson; }
        public void setContactPerson(String value) { contactPerson = value; }
        public String getEmail() { return email; }
        public void setEmail(String value) { email = value; }
        public String getMobile() { return mobile; }
        public void setMobile(String value) { mobile = value; }
        public String getOrganizationName() { return organizationName; }
        public void setOrganizationName(String value) { organizationName = value; }
        public String getAddress() { return address; }
        public void setAddress(String value) { address = value; }
    }
}
