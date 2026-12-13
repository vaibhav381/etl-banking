package com.example.banking.slam.service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import java.util.Map;
import java.util.UUID;
@Service
public class FileUploadService {
    private final S3Client s3;
    private final KafkaTemplate<String,String> kafka;
    private final JdbcTemplate jdbc;
    private final String bucket;
    public FileUploadService(S3Client s3, KafkaTemplate<String,String> kafka, JdbcTemplate jdbc,
                             @Value("${app.s3.bucket}") String bucket) {
        this.s3=s3; this.kafka=kafka; this.jdbc=jdbc; this.bucket=bucket;
    }
    public Map<String,Object> upload(MultipartFile file, String period, String type) {
        if (file.isEmpty()) throw new IllegalArgumentException("Uploaded file is empty");
        String name=file.getOriginalFilename();
        if (name==null || !name.toLowerCase().endsWith(".csv")) throw new IllegalArgumentException("Only CSV files are accepted");
        if (period==null || !period.matches("\\d{6}")) throw new IllegalArgumentException("reportingPeriod must use YYYYMM format");
        String id=UUID.randomUUID().toString();
        String key=period+"/"+id+"/"+name;
        try {
            s3.putObject(PutObjectRequest.builder().bucket(bucket).key(key).contentType("text/csv").build(),
                RequestBody.fromBytes(file.getBytes()));
        } catch (Exception e) { throw new IllegalStateException("S3 upload failed: "+e.getMessage(),e); }
        jdbc.update("INSERT INTO file_audit(file_id,file_name,reporting_period,submission_type,bucket_name,object_key,status) VALUES (?,?,?,?,?,?,?)",
            id,name,period,type,bucket,key,"UPLOADED");
        String event="{\"fileId\":\""+id+"\",\"fileName\":\""+name.replace("\"","")+"\",\"reportingPeriod\":\""+period+"\",\"bucket\":\""+bucket+"\",\"objectKey\":\""+key+"\"}";
        kafka.send("file-upload-events",id,event);
        return Map.of("fileId",id,"fileName",name,"reportingPeriod",period,"status","UPLOADED_AND_EVENT_SENT");
    }
}
