package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.College;
import com.eventmanagement.system.repository.CollegeRepository;
import com.eventmanagement.system.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class CollegeService {
    private final CollegeRepository repository;
    private final UserRepository userRepository;
    public CollegeService(CollegeRepository repository, UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<College> list(String state) {
        if (state == null || state.isBlank()) return repository.findAll();
        return repository.findByStateIgnoreCaseOrderByCollegeTypeAscCollegeNameAsc(state.trim());
    }

    @Transactional
    public College save(Long id, CollegeRequest request) {
        String name = require(request.collegeName(), "College name is required");
        String type = require(request.collegeType(), "Choose a college category");
        String state = require(request.state(), "State is required");
        College college = id == null ? new College() : repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("College not found"));
        college.setCollegeName(name);
        college.setCollegeType(type);
        college.setState(state);
        college.setCity(trim(request.city()));
        college.setAddress(trim(request.address()));
        if (college.getActive() == null) college.setActive(true);
        return repository.save(college);
    }

    @Transactional
    public College setActive(Long id, boolean active) {
        College college = repository.findById(id).orElseThrow(() -> new IllegalArgumentException("College not found"));
        college.setActive(active);
        return repository.save(college);
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) throw new IllegalArgumentException("College not found");
        if (userRepository.existsByCollege_CollegeId(id)) {
            throw new IllegalArgumentException("This college still has users. Deactivate it instead of deleting it.");
        }
        repository.deleteById(id);
    }

    @Transactional
    public int importCsv(String csv) {
        if (csv == null || csv.isBlank()) throw new IllegalArgumentException("Upload a CSV containing college records.");
        String[] lines = csv.split("\\R");
        int saved = 0;
        for (int i=1; i<lines.length; i++) {
            if (lines[i].isBlank()) continue;
            List<String> cells = parseCsvLine(lines[i]);
            if (cells.size() < 3) throw new IllegalArgumentException("CSV row " + (i+1) + " must contain collegeName,collegeType,state,city,address.");
            CollegeRequest request = new CollegeRequest(cell(cells,0), cell(cells,1), cell(cells,4), cell(cells,3), cell(cells,2));
            if (request.collegeName() == null || request.collegeName().isBlank() || request.collegeType() == null || request.state() == null)
                throw new IllegalArgumentException("CSV row " + (i+1) + " is missing a college name, type, or state.");
            if (!repository.existsByCollegeNameIgnoreCaseAndCityIgnoreCaseAndStateIgnoreCase(request.collegeName().trim(), request.city() == null ? "" : request.city().trim(), request.state().trim())) { save(null, request); saved++; }
        }
        return saved;
    }

    private String cell(List<String> cells, int index) { return index < cells.size() && !cells.get(index).isBlank() ? cells.get(index).trim() : null; }
    private List<String> parseCsvLine(String line) {
        java.util.ArrayList<String> values = new java.util.ArrayList<>(); StringBuilder value = new StringBuilder(); boolean quoted = false;
        for (int i=0;i<line.length();i++) { char c=line.charAt(i); if (c=='"') { if (quoted && i+1<line.length() && line.charAt(i+1)=='"') { value.append('"'); i++; } else quoted=!quoted; } else if (c==',' && !quoted) { values.add(value.toString()); value.setLength(0); } else value.append(c); }
        values.add(value.toString()); return values;
    }

    private String require(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        return value.trim();
    }
    private String trim(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    public record CollegeRequest(String collegeName, String collegeType, String address, String city, String state) { }
}
