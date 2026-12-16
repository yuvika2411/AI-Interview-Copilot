package com.aiinterview.copilot.controller;

import com.aiinterview.copilot.dto.PracticeDtos.*;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.service.StudentPracticeService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/users/practice")
public class StudentPracticeController {
    private final StudentPracticeService practice;

    public StudentPracticeController(StudentPracticeService practice) { this.practice = practice; }

    @PostMapping("/resume-improvement")
    public BulletReview improve(@AuthenticationPrincipal User user, @Valid @RequestBody BulletSelection selection) throws IOException {
        return practice.improve(user, selection);
    }

    @PostMapping("/drills")
    public DrillView start(@AuthenticationPrincipal User user, @Valid @RequestBody BulletSelection selection) throws IOException {
        return practice.start(user, selection);
    }

    @GetMapping("/drills")
    public List<DrillView> drills(@AuthenticationPrincipal User user) { return practice.drills(user); }

    @GetMapping("/drills/{id}")
    public DrillView drill(@AuthenticationPrincipal User user, @PathVariable String id) { return practice.drill(user, id); }

    @PostMapping("/drills/{id}/answers")
    public DrillView answer(@AuthenticationPrincipal User user, @PathVariable String id, @RequestParam int turn,
                            @Valid @RequestBody Answer answer) throws IOException {
        return practice.answer(user, id, turn, answer);
    }

    @PostMapping("/replays")
    public ReplayView replay(@AuthenticationPrincipal User user, @Valid @RequestBody ReplayRequest request) throws IOException {
        return practice.replay(user, request);
    }

    @GetMapping("/replays")
    public List<ReplayView> replays(@AuthenticationPrincipal User user) { return practice.replays(user); }

    @GetMapping("/replays/{id}")
    public ReplayView replay(@AuthenticationPrincipal User user, @PathVariable String id) { return practice.replay(user, id); }

    @PostMapping("/job-match")
    public List<Match> compare(@AuthenticationPrincipal User user, @Valid @RequestBody JobDescription job) throws IOException {
        return practice.compare(user, job);
    }
}
