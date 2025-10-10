package com.grampanchayat.erp.controller;

import com.grampanchayat.erp.dto.response.ApiResponse;
import com.grampanchayat.erp.entity.Scheme;
import com.grampanchayat.erp.repository.SchemeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/schemes")
@CrossOrigin(origins = "*", maxAge = 3600)
public class SchemeController {

    @Autowired
    private SchemeRepository schemeRepository;

    @GetMapping("/active")
    public ResponseEntity<List<Scheme>> getActiveSchemes() {
        List<Scheme> schemes = schemeRepository.findActiveSchemes();
        return ResponseEntity.ok(schemes);
    }

    @GetMapping
    public ResponseEntity<List<Scheme>> getAllSchemes() {
        List<Scheme> schemes = schemeRepository.findAll();
        return ResponseEntity.ok(schemes);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Scheme> getSchemeById(@PathVariable Long id) {
        Optional<Scheme> scheme = schemeRepository.findById(id);
        return scheme.map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<Scheme> createScheme(@RequestBody Scheme scheme) {
        Scheme savedScheme = schemeRepository.save(scheme);
        return ResponseEntity.ok(savedScheme);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<Scheme> updateScheme(@PathVariable Long id,
                                               @RequestBody Scheme schemeDetails) {
        if (!schemeRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        schemeDetails.setId(id);
        Scheme updatedScheme = schemeRepository.save(schemeDetails);
        return ResponseEntity.ok(updatedScheme);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse> deleteScheme(@PathVariable Long id) {
        if (!schemeRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        schemeRepository.deleteById(id);
        return ResponseEntity.ok(ApiResponse.success("Scheme deleted successfully"));
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<Scheme>> getSchemesByStatus(@PathVariable String status) {
        List<Scheme> schemes = schemeRepository.findByStatus(
                com.grampanchayat.erp.entity.SchemeStatus.valueOf(status.toUpperCase()));
        return ResponseEntity.ok(schemes);
    }
}