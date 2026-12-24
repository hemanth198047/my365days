package com.my365days.workbook;

import com.my365days.core.*;
import java.io.IOException;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Preview first, then commit the same file. Uploaded files are not stored. */
@RestController
@RequestMapping("/api/import")
public class ImportController {
    private final WorkbookReader reader;
    private final ImportService service;
    private final Current current;

    ImportController(WorkbookReader reader, ImportService service, Current current) {
        this.reader = reader;
        this.service = service;
        this.current = current;
    }

    @PostMapping("/preview")
    public Map<String, Object> preview(@RequestParam MultipartFile file) throws IOException {
        PlanData p = reader.read(file.getBytes());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("year", p.year);
        out.put("name", p.name);
        out.put("profile", p.profile);
        out.put("incomeStream", p.sideStream);
        out.put("counts", Map.of("goals", p.goals.size(), "dailyPlans", p.days.size(), "hourBlocks", p.hours.size(),
                "weeklyReviews", p.weeks.size(), "routines", p.routines.size(), "focusSteps", p.steps.size(), "incomeTargets", p.target == null ? 0 : 1));
        out.put("areas", p.days.stream().flatMap(d -> d.tracks().stream()).map(PlanData.Track::area).distinct().toList());
        out.put("sample", p.hours.stream().limit(24).toList());
        out.put("warnings", p.warnings);
        return out;
    }

    @PostMapping("/commit")
    public Map<String, Object> commit(@RequestParam MultipartFile file) throws IOException {
        PlanData p = reader.read(file.getBytes());
        Map<String, Object> out = new LinkedHashMap<>(service.save(current.user(), current.workspace(), p));
        out.put("warnings", p.warnings);
        return out;
    }
}
