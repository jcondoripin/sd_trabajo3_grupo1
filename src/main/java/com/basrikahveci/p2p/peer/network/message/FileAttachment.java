package com.basrikahveci.p2p.peer.network.message;

import com.basrikahveci.p2p.peer.Peer;
import com.basrikahveci.p2p.peer.network.Connection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * Message that contains a file attachment
 * Allows peers to send files to other peers in the network
 */
public class FileAttachment implements Message {

    private static final Logger LOGGER = LoggerFactory.getLogger(FileAttachment.class);

    private static final long serialVersionUID = 1L;

    private final String fileId;
    private final String fileName;
    private final byte[] fileContent;
    private final String senderPeerName;
    private final long fileSize;
    private final long timestamp;

    public FileAttachment(String fileName, byte[] fileContent, String senderPeerName) {
        this.fileId = UUID.randomUUID().toString();
        this.fileName = fileName;
        this.fileContent = fileContent;
        this.senderPeerName = senderPeerName;
        this.fileSize = fileContent.length;
        this.timestamp = System.currentTimeMillis();
    }

    public String getFileId() {
        return fileId;
    }

    public String getFileName() {
        return fileName;
    }

    public byte[] getFileContent() {
        return fileContent;
    }

    public String getSenderPeerName() {
        return senderPeerName;
    }

    public long getFileSize() {
        return fileSize;
    }

    public long getTimestamp() {
        return timestamp;
    }

    @Override
    public void handle(Peer peer, Connection connection) {
        LOGGER.info("FileAttachment received: fileName={}, fileSize={} bytes, from={}, fileId={}", 
                fileName, fileSize, senderPeerName, fileId);
        
        // Store the received file
        String outputPath = "received_files/" + fileId + "_" + fileName;
        peer.handleFileAttachment(this, outputPath, connection);
    }

    @Override
    public String toString() {
        return "FileAttachment{" +
                "fileId='" + fileId + '\'' +
                ", fileName='" + fileName + '\'' +
                ", fileSize=" + fileSize +
                ", senderPeerName='" + senderPeerName + '\'' +
                ", timestamp=" + timestamp +
                '}';
    }
}
