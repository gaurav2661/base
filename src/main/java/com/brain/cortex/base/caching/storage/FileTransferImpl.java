package com.brain.cortex.base.caching.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Uri;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.regex.Pattern;

@Service
@Slf4j
@ConditionalOnProperty(value = "application.s3.enabled", havingValue = "true")
public class FileTransferImpl implements FileTransfer {

  private static final Pattern S3_URL_PATTERN =
      Pattern.compile(
          "^(s3://|https?://([^/]+\\.)?s3[.-][a-z0-9-]+\\.amazonaws\\.com/)([^/]+)/(.*)$");
  private final S3Client amazonS3;

  public FileTransferImpl(S3Client amazonS3) {
    this.amazonS3 = amazonS3;
  }

  @Override
  public void uploadFile(String bucketName, String key, String localFilePath) {
    PutObjectRequest putObjectRequest =
        PutObjectRequest.builder().key(key).bucket(bucketName).build();
    amazonS3.putObject(putObjectRequest, Paths.get(localFilePath));
    log.info("Uploaded file to s3://" + bucketName + "/" + key);
  }

  /** Downloads a file from the given URL to a local path. */
  @Override
  public void downloadFile(String url, String destinationPath)
      throws IOException, URISyntaxException {
    if (isS3Url(url)) {
      S3Uri amazonS3URI = S3Uri.builder().uri(new URI(url)).build();
      downloadFromS3(amazonS3URI.bucket().get(), amazonS3URI.key().get(), destinationPath);
    } else if (isPublicHttpUrl(url)) {
      downloadFromHttp(url, destinationPath);
    } else {
      throw new IllegalArgumentException("Unsupported URL format: " + url);
    }
  }

  /** Determines if the URL is an S3 URL. */
  public static boolean isS3Url(String url) {
    return S3_URL_PATTERN.matcher(url).matches();
  }

  /** Determines if the URL is a public HTTP(S) URL. */
  public static boolean isPublicHttpUrl(String url) {
    try {
      URL u = new URL(url);
      return ("http".equalsIgnoreCase(u.getProtocol())
          || "https".equalsIgnoreCase(u.getProtocol()));
    } catch (Exception e) {
      return false;
    }
  }

  /** Download a file from public HTTP(S). */
  private static void downloadFromHttp(String urlString, String destinationPath)
      throws IOException {
    log.info("Downloading from public URL: " + urlString);
    try (InputStream in = new URL(urlString).openStream()) {
      Files.copy(in, Paths.get(destinationPath), StandardCopyOption.REPLACE_EXISTING);
    }
  }

  public void downloadFromS3(String bucketName, String key, String destinationLocalPath) {
    int maxAttempts = 10;
    int attempt = 0;
    boolean success = false;
    while (attempt < maxAttempts && !success) {
      try {
        attempt++;
        GetObjectRequest getRequest =
            GetObjectRequest.builder().bucket(bucketName).key(key).build();
        amazonS3.getObject(getRequest, Paths.get(destinationLocalPath));
        log.info(
            "Downloaded file from s3://" + bucketName + "/" + key + " to " + destinationLocalPath);
        success = true;
      } catch (Exception e) {
        log.info("Download failed on attempt " + attempt + ": " + e.getMessage());

        if (attempt == maxAttempts) {
          throw new RuntimeException(
              "Failed to download file from S3 after " + maxAttempts + " attempts", e);
        }
        try {
          Thread.sleep(1000); // Simple exponential backoff
        } catch (InterruptedException ie) {
          Thread.currentThread().interrupt();
          throw new RuntimeException("Thread interrupted during retry wait", ie);
        }
      }
    }
  }

  @Override
  public String getS3Uri(String bucket, String key) {
    S3Presigner presigner =
        S3Presigner.builder()
            .region(Region.AP_SOUTH_1)
            .credentialsProvider(DefaultCredentialsProvider.create())
            .build();
    GetObjectRequest getObjectRequest = GetObjectRequest.builder().bucket(bucket).key(key).build();
    GetObjectPresignRequest presignRequest =
        GetObjectPresignRequest.builder()
            .signatureDuration(Duration.ofMinutes(15))
            .getObjectRequest(getObjectRequest)
            .build();
    String presignUrl = presigner.presignGetObject(presignRequest).url().toString();
    presigner.close();
    return presignUrl;
  }

  @Override
  public void copyFile(String source, String destination) throws IOException {
    Files.copy(Paths.get(source), Paths.get(destination), StandardCopyOption.REPLACE_EXISTING);
  }

  @Override
  public void deleteFile(String s3url) throws URISyntaxException {
    S3Uri amazonS3URI = S3Uri.builder().uri(new URI(s3url)).build();
    String bucket = amazonS3URI.bucket().get();
    String key = amazonS3URI.key().get();
    DeleteObjectRequest deleteObjectRequest =
        DeleteObjectRequest.builder().bucket(bucket).key(key).build();
    amazonS3.deleteObject(deleteObjectRequest);
  }
}
