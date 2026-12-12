package com.aiinterview.copilot.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@Service
public class CloudinaryService {

    private final Cloudinary cloudinary;

    public CloudinaryService(Cloudinary cloudinary) {
        this.cloudinary = cloudinary;
    }

    public Map<String, Object> uploadResume(
            MultipartFile file,
            String userId
    ) throws IOException {

        return cloudinary.uploader().upload(
                file.getBytes(),
                ObjectUtils.asMap(
                        "resource_type", "raw",
                        "folder", "ai-interview-copilot/resumes",
                        "public_id", userId + "_resume",
                        "overwrite", true
                )
        );
    }

    public void deleteResume(String publicId) throws IOException {
        Map<?, ?> result = cloudinary.uploader().destroy(
                publicId,
                ObjectUtils.asMap(
                        "resource_type", "raw"
                )
        );
        if (!"ok".equals(result.get("result")) && !"not found".equals(result.get("result"))) {
            throw new IOException("Resume storage deletion failed");
        }
    }

}