package com.textilequote.file;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.ServerSideEncryption;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;

/** AWS S3 (or any S3-compatible store such as MinIO). Objects are private; access is via presigned URLs. */
public class S3StorageService implements StorageService {

    private final S3Client client;
    private final S3Presigner presigner;
    private final String bucket;
    private final boolean awsHosted;

    public S3StorageService(StorageProperties.S3 config) {
        this.bucket = config.bucket();
        this.awsHosted = isBlank(config.endpoint());
        AwsCredentialsProvider credentials = isBlank(config.accessKey())
                ? DefaultCredentialsProvider.builder().build()
                : StaticCredentialsProvider.create(AwsBasicCredentials.create(config.accessKey(), config.secretKey()));
        S3Configuration s3Config = S3Configuration.builder().pathStyleAccessEnabled(config.pathStyle()).build();
        Region region = Region.of(config.region());

        var clientBuilder = S3Client.builder().region(region).credentialsProvider(credentials)
                .serviceConfiguration(s3Config);
        if (!awsHosted) {
            clientBuilder.endpointOverride(URI.create(config.endpoint()));
        }
        this.client = clientBuilder.build();

        String presignEndpoint = !isBlank(config.publicEndpoint()) ? config.publicEndpoint() : config.endpoint();
        var presignerBuilder = S3Presigner.builder().region(region).credentialsProvider(credentials)
                .serviceConfiguration(s3Config);
        if (!isBlank(presignEndpoint)) {
            presignerBuilder.endpointOverride(URI.create(presignEndpoint));
        }
        this.presigner = presignerBuilder.build();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    @Override
    public void put(String key, byte[] content, String contentType) {
        var request = PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType);
        if (awsHosted) {
            request.serverSideEncryption(ServerSideEncryption.AES256);
        }
        client.putObject(request.build(), RequestBody.fromBytes(content));
    }

    @Override
    public byte[] get(String key) {
        return client.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(key).build()).asByteArray();
    }

    @Override
    public void delete(String key) {
        client.deleteObject(b -> b.bucket(bucket).key(key));
    }

    @Override
    public Optional<String> presignedUrl(String key, String contentType, String downloadName, Duration ttl) {
        String disposition = "inline; filename=\"" + downloadName.replace("\"", "") + "\"";
        var presigned = presigner.presignGetObject(p -> p.signatureDuration(ttl)
                .getObjectRequest(g -> g.bucket(bucket).key(key)
                        .responseContentType(contentType).responseContentDisposition(disposition)));
        return Optional.of(presigned.url().toString());
    }
}
