package com.brain.cortex.base.caching.storage;

import java.io.IOException;
import java.net.URISyntaxException;

public interface FileTransfer {
  void uploadFile(String bucketName, String key, String filePath);

  void downloadFile(String urlString, String destinationPath)
      throws IOException, URISyntaxException;

  String getS3Uri(String bucket, String key);

  void copyFile(String source, String destination) throws IOException;

  void deleteFile(String url) throws URISyntaxException;
}
