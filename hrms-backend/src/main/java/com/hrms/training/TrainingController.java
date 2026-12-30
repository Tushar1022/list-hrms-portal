package com.hrms.training;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudService;
import com.hrms.security.RequirePermission;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/training")
public class TrainingController {

    private final TrainingService trainingService;
    private final AssessmentRepository assessmentRepository;
    private final CompletionRecordRepository completionRecordRepository;
    private final CourseRepository courseRepository;

    public TrainingController(TrainingService trainingService,
                              AssessmentRepository assessmentRepository,
                              CompletionRecordRepository completionRecordRepository,
                              CourseRepository courseRepository) {
        this.trainingService = trainingService;
        this.assessmentRepository = assessmentRepository;
        this.completionRecordRepository = completionRecordRepository;
        this.courseRepository = courseRepository;
    }

    @PostMapping("/assignments")
    @RequirePermission("TRAINING.ASSIGN")
    public ApiResponse<List<CourseAssignment>> assign(@RequestBody TrainingService.AssignRequest request) {
        return ApiResponse.ok("Assignments created", trainingService.assign(request));
    }

    @GetMapping("/assignments/mine")
    @RequirePermission("TRAINING.VIEW")
    public ApiResponse<List<Map<String, Object>>> mine() {
        return ApiResponse.ok(trainingService.myAssignments());
    }

    @GetMapping("/assignments")
    @RequirePermission("TRAINING.REPORT.VIEW")
    public ApiResponse<List<Map<String, Object>>> all(@RequestParam(required = false) Long courseId,
                                                      @RequestParam(required = false) String status) {
        return ApiResponse.ok(trainingService.allAssignments(courseId, status));
    }

    @PostMapping("/assignments/{id}/progress")
    @RequirePermission("TRAINING.VIEW")
    public ApiResponse<CourseAssignment> progress(@PathVariable Long id) {
        return ApiResponse.ok("Assignment updated", trainingService.markInProgress(id));
    }

    @GetMapping("/assessments")
    @RequirePermission("TRAINING.VIEW")
    public ApiResponse<List<Assessment>> assessments(@RequestParam(required = false) Long courseId) {
        List<Assessment> list = courseId == null ? assessmentRepository.findAll() : assessmentRepository.findByCourseIdOrderByIdAsc(courseId);
        return ApiResponse.ok(list);
    }

    @PostMapping("/assessments")
    @RequirePermission("TRAINING.COURSE.MANAGE")
    public ApiResponse<Assessment> createAssessment(@RequestBody Assessment assessment) {
        if (assessment.getCourseId() == null) throw new com.hrms.common.BusinessException("courseId is required");
        courseRepository.findById(assessment.getCourseId()).orElseThrow(() -> new com.hrms.common.ResourceNotFoundException("Course", assessment.getCourseId()));
        if (assessment.getTitle() == null || assessment.getTitle().isBlank()) throw new com.hrms.common.BusinessException("title is required");
        return ApiResponse.ok("Assessment created", assessmentRepository.save(assessment));
    }

    @PutMapping("/assessments/{id}")
    @RequirePermission("TRAINING.COURSE.MANAGE")
    public ApiResponse<Assessment> updateAssessment(@PathVariable Long id, @RequestBody Assessment patch) {
        Assessment existing = assessmentRepository.findById(id).orElseThrow(() -> new com.hrms.common.ResourceNotFoundException("Assessment", id));
        CrudService.copyNonNull(patch, existing);
        return ApiResponse.ok("Assessment updated", assessmentRepository.save(existing));
    }

    @DeleteMapping("/assessments/{id}")
    @RequirePermission("TRAINING.COURSE.MANAGE")
    public ApiResponse<Assessment> deleteAssessment(@PathVariable Long id) {
        Assessment existing = assessmentRepository.findById(id).orElseThrow(() -> new com.hrms.common.ResourceNotFoundException("Assessment", id));
        existing.setActive(false);
        return ApiResponse.ok("Assessment deactivated", assessmentRepository.save(existing));
    }

    @PostMapping("/assessments/{id}/attempt")
    @RequirePermission("TRAINING.VIEW")
    public ApiResponse<AssessmentAttempt> attempt(@PathVariable Long id, @RequestBody TrainingService.AttemptRequest request) {
        return ApiResponse.ok("Attempt recorded", trainingService.attempt(id, request));
    }

    @GetMapping("/completions")
    @RequirePermission("TRAINING.REPORT.VIEW")
    public ApiResponse<List<Map<String, Object>>> completions(@RequestParam(required = false) Long courseId,
                                                              @RequestParam(required = false) Long employeeId) {
        return ApiResponse.ok(trainingService.completions(courseId, employeeId));
    }

    @GetMapping("/completions/mine")
    @RequirePermission("TRAINING.VIEW")
    public ApiResponse<List<Map<String, Object>>> myCompletions() {
        return ApiResponse.ok(trainingService.myCompletions());
    }

    @GetMapping("/reports")
    @RequirePermission("TRAINING.REPORT.VIEW")
    public ApiResponse<Map<String, Object>> report() {
        return ApiResponse.ok(trainingService.report());
    }

    @GetMapping("/reports/export")
    @RequirePermission("TRAINING.REPORT.VIEW")
    public ResponseEntity<byte[]> export() {
        return trainingService.exportAssignments();
    }
}
