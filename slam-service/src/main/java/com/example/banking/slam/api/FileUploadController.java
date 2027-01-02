package com.example.banking.slam.api;

import com.example.banking.slam.entity.FileAudit;
import com.example.banking.slam.service.FileUploadService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/files")
@CrossOrigin(origins = "http://localhost:5173")
public class FileUploadController {

    private final FileUploadService service;

    public FileUploadController(FileUploadService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("reportingPeriod") String reportingPeriod,
            @RequestParam(defaultValue = "BSST") String submissionType
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.upload(file, reportingPeriod, submissionType));
    }

    @GetMapping("/data")
    public ResponseEntity<List<FileAudit>> getData(){
       List<FileAudit> allFiles =  service.getAllFileAuditDetails();
       return ResponseEntity.ok(allFiles);
    }
}
