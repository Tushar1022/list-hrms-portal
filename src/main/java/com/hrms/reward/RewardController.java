package com.hrms.reward;

import com.hrms.common.ApiResponse;
import com.hrms.security.RequirePermission;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rewards")
public class RewardController {

    private final RewardService rewardService;

    public RewardController(RewardService rewardService) {
        this.rewardService = rewardService;
    }

    @GetMapping("/recognitions")
    @RequirePermission("REWARD.VIEW")
    public ApiResponse<List<Map<String, Object>>> feed(@RequestParam(required = false) String visibility,
                                                       @RequestParam(required = false) String status) {
        return ApiResponse.ok(rewardService.feed(visibility, status));
    }

    @GetMapping("/recognitions/my")
    @RequirePermission("REWARD.VIEW")
    public ApiResponse<List<Map<String, Object>>> myRecognitions() {
        return ApiResponse.ok(rewardService.mine());
    }

    @PostMapping("/recognitions")
    @RequirePermission("REWARD.NOMINATE")
    public ApiResponse<Recognition> submit(@RequestBody Recognition request) {
        return ApiResponse.ok("Recognition submitted", rewardService.submit(request));
    }

    @PostMapping("/recognitions/{id}/decide")
    @RequirePermission("REWARD.APPROVE.ALL")
    public ApiResponse<Recognition> decide(@PathVariable Long id, @RequestBody DecisionRequest request) {
        return ApiResponse.ok("Decision recorded", rewardService.decide(id, request.getDecision(), request.getComments()));
    }

    @GetMapping("/nominations")
    @RequirePermission("REWARD.VIEW")
    public ApiResponse<List<AwardNomination>> nominations(@RequestParam(required = false) Long employeeId) {
        return ApiResponse.ok(rewardService.nominations(employeeId));
    }

    @PostMapping("/nominations")
    @RequirePermission("REWARD.NOMINATE")
    public ApiResponse<AwardNomination> nominate(@RequestBody RewardService.NominateRequest request) {
        return ApiResponse.ok("Nomination submitted", rewardService.nominate(request));
    }

    @PostMapping("/nominations/{id}/decide")
    @RequirePermission("REWARD.APPROVE.ALL")
    public ApiResponse<AwardNomination> decideNomination(@PathVariable Long id, @RequestBody DecisionRequest request) {
        return ApiResponse.ok("Decision recorded", rewardService.decideNomination(id, request.getDecision(), request.getComments()));
    }

    @GetMapping("/reports")
    @RequirePermission("REWARD.REPORT.VIEW")
    public ApiResponse<Map<String, Object>> report() {
        return ApiResponse.ok(rewardService.report());
    }

    @Getter
    @Setter
    public static class DecisionRequest {
        private String decision;
        private String comments;
    }
}
