package com.example.banking.etl.service;
import com.example.banking.etl.messaging.FileUploadedEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
@Service
public class EtlFileProcessor {
    private final S3Client s3;
    private final JdbcTemplate jdbc;
    public EtlFileProcessor(S3Client s3,JdbcTemplate jdbc) { this.s3=s3; this.jdbc=jdbc; }
    public void process(FileUploadedEvent event) throws Exception {
        jdbc.update("INSERT INTO etl_file(file_id,file_name,reporting_period,status) VALUES (?,?,?,'PROCESSING') ON DUPLICATE KEY UPDATE status='PROCESSING'",
            event.fileId(),event.fileName(),event.reportingPeriod());
        try (ResponseInputStream<GetObjectResponse> input=s3.getObject(GetObjectRequest.builder().bucket(event.bucket()).key(event.objectKey()).build());
             BufferedReader reader=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))) {
            long rows=reader.lines().skip(1).filter(line -> !line.isBlank()).count();
            jdbc.update("UPDATE etl_file SET status='COMPLETED',records_processed=? WHERE file_id=?",rows,event.fileId());
        } catch(Exception ex) {
            String message=ex.getMessage()==null ? "Unknown processing error" : ex.getMessage();
            jdbc.update("UPDATE etl_file SET status='FAILED',error_message=? WHERE file_id=?",message.substring(0,Math.min(900,message.length())),event.fileId());
            throw ex;
        }
    }
}
