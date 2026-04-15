package com.basrikahveci.p2p.peer;

import com.basrikahveci.p2p.peer.network.Connection;
import com.basrikahveci.p2p.peer.network.message.FileAttachment;
import com.basrikahveci.p2p.peer.network.message.ping.CancelPongs;
import com.basrikahveci.p2p.peer.network.message.ping.Ping;
import com.basrikahveci.p2p.peer.network.message.ping.Pong;
import com.basrikahveci.p2p.peer.service.ConnectionService;
import com.basrikahveci.p2p.peer.service.LeadershipService;
import com.basrikahveci.p2p.peer.service.PingService;
import io.netty.channel.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import static java.lang.Math.min;

public class Peer {

    private static final Logger LOGGER = LoggerFactory.getLogger(Peer.class);

    public static final Random RANDOM = new Random();

    private final Config config;

    private final ConnectionService connectionService;

    private final PingService pingService;

    private final LeadershipService leadershipService;

    private Channel bindChannel;

    private boolean running = true;

    public Peer(Config config, ConnectionService connectionService, PingService pingService, LeadershipService leadershipService) {
        this.config = config;
        this.connectionService = connectionService;
        this.pingService = pingService;
        this.leadershipService = leadershipService;
    }

    public void handleConnectionOpened(Connection connection, String leaderName) {
        if (isShutdown()) {
            LOGGER.warn("New connection of {} ignored since not running", connection.getPeerName());
            return;
        }

        if (connection.getPeerName().equals(config.getPeerName())) {
            LOGGER.error("Can not connect to itself. Closing new connection.");
            connection.close();
            return;
        }

        connectionService.addConnection(connection);
        if (leaderName != null) {
            final String currentLeaderName = leadershipService.getLeaderName();
            if (currentLeaderName == null) {
                leadershipService.handleLeader(connection, leaderName);
            } else if (!leaderName.equals(currentLeaderName)) {
                LOGGER.info("Known leader {} and leader {} announced by {} are different.", currentLeaderName, leaderName, connection);
                leadershipService.scheduleElection();
            }
        }
        pingService.propagatePingsToNewConnection(connection);
    }

    public void handleConnectionClosed(Connection connection) {
        if (connection == null) {
            return;
        }

        final String connectionPeerName = connection.getPeerName();
        if (connectionPeerName == null || connectionPeerName.equals(config.getPeerName())) {
            return;
        }

        if (connectionService.removeConnection(connection)) {
            cancelPings(connection, connectionPeerName);
            cancelPongs(connectionPeerName);
        }

        if (connectionPeerName.equals(leadershipService.getLeaderName())) {
            LOGGER.warn("Starting an election since connection to current leader {} is closed.", connectionPeerName);
            leadershipService.scheduleElection();
        }
    }

    public void cancelPings(final Connection connection, final String removedPeerName) {
        if (running) {
            pingService.cancelPings(connection, removedPeerName);
        } else {
            LOGGER.warn("Pings of {} can't be cancelled since not running", removedPeerName);
        }
    }

    public void handlePing(Connection connection, Ping ping) {
        if (running) {
            pingService.handlePing((InetSocketAddress) bindChannel.localAddress(), connection, ping);
        } else {
            LOGGER.warn("Ping of {} is ignored since not running", connection.getPeerName());
        }
    }

    public void handlePong(Connection connection, Pong pong) {
        if (running) {
            pingService.handlePong(pong);
        } else {
            LOGGER.warn("Pong of {} is ignored since not running", connection.getPeerName());
        }
    }

    public void keepAlivePing() {
        if (isShutdown()) {
            LOGGER.warn("Periodic ping ignored since not running");
            return;
        }

        final int numberOfConnections = connectionService.getNumberOfConnections();
        if (numberOfConnections > 0) {
            final boolean discoveryPingEnabled = numberOfConnections < config.getMinNumberOfActiveConnections();
            pingService.keepAlive(discoveryPingEnabled);
        } else {
            LOGGER.debug("No auto ping since there is no connection");
        }
    }

    public void timeoutPings() {
        if (isShutdown()) {
            LOGGER.warn("Timeout pings ignored since not running");
            return;
        }

        final Collection<Pong> pongs = pingService.timeoutPings();
        final int availableConnectionSlots =
                config.getMinNumberOfActiveConnections() - connectionService.getNumberOfConnections();

        if (availableConnectionSlots > 0) {
            List<Pong> notConnectedPeers = new ArrayList<>();
            for (Pong pong : pongs) {
                if (!config.getPeerName().equals(pong.getPeerName()) && !connectionService
                        .isConnectedTo(pong.getPeerName())) {
                    notConnectedPeers.add(pong);
                }
            }

            Collections.shuffle(notConnectedPeers);
            for (int i = 0, j = min(availableConnectionSlots, notConnectedPeers.size()); i < j; i++) {
                final Pong peerToConnect = notConnectedPeers.get(i);
                final String host = peerToConnect.getServerHost();
                final int port = peerToConnect.getServerPort();
                LOGGER.info("Auto-connecting to {} via {}:{}", peerToConnect.getPeerName(), peerToConnect.getPeerName(), host,
                        port);
                connectTo(host, port, null);
            }
        }
    }

    public void cancelPongs(final String removedPeerName) {
        if (isShutdown()) {
            LOGGER.warn("Pongs of {} not cancelled since not running", removedPeerName);
            return;
        }

        pingService.cancelPongs(removedPeerName);
    }

    public void handleLeader(final Connection connection, String leaderName) {
        if (isShutdown()) {
            LOGGER.warn("Leader announcement of {} from connection {} ignored since not running", leaderName, connection.getPeerName());
            return;
        }

        leadershipService.handleLeader(connection, leaderName);
    }

    public void handleElection(final Connection connection) {
        if (isShutdown()) {
            LOGGER.warn("Election of {} ignored since not running", connection.getPeerName());
            return;
        }

        leadershipService.handleElection(connection);
    }

    public void handleRejection(final Connection connection) {
        if (isShutdown()) {
            LOGGER.warn("Rejection of {} ignored since not running", connection.getPeerName());
            return;

        }

        leadershipService.handleRejection(connection);
    }

    public void scheduleElection() {
        if (isShutdown()) {
            LOGGER.warn("Election not scheduled since not running");
            return;
        }

        leadershipService.scheduleElection();
    }

    public void disconnect(final String peerName) {
        if (isShutdown()) {
            LOGGER.warn("Not disconnected from {} since not running", peerName);
            return;
        }

        final Connection connection = connectionService.getConnection(peerName);
        if (connection != null) {
            LOGGER.info("Disconnecting this peer {} from {}", config.getPeerName(), peerName);
            connection.close();
        } else {
            LOGGER.warn("This peer {} is not connected to {}", config.getPeerName(), peerName);
        }
    }

    public String getLeaderName() {
        return leadershipService.getLeaderName();
    }

    public void setBindChannel(final Channel bindChannel) {
        this.bindChannel = bindChannel;
    }

    public void ping(final CompletableFuture<Collection<String>> futureToNotify) {
        if (isShutdown()) {
            futureToNotify.completeExceptionally(new RuntimeException("Disconnected!"));
            return;
        }

        pingService.ping(futureToNotify);
    }

    public void leave(final CompletableFuture<Void> futureToNotify) {
        if (isShutdown()) {
            LOGGER.warn("{} already shut down!", config.getPeerName());
            futureToNotify.complete(null);
            return;
        }

        bindChannel.closeFuture().addListener(future -> {
            if (future.isSuccess()) {
                futureToNotify.complete(null);
            } else {
                futureToNotify.completeExceptionally(future.cause());
            }
        });

        pingService.cancelOwnPing();
        pingService.cancelPongs(config.getPeerName());
        final CancelPongs cancelPongs = new CancelPongs(config.getPeerName());
        for (Connection connection : connectionService.getConnections()) {
            connection.send(cancelPongs);
            connection.close();
        }
        bindChannel.close();
        running = false;
    }

    public void connectTo(final String host, final int port, final CompletableFuture<Void> futureToNotify) {
        if (running) {
            connectionService.connectTo(this, host, port, futureToNotify);
        } else {
            futureToNotify.completeExceptionally(new RuntimeException("Server is not running"));
        }
    }

    private boolean isShutdown() {
        return !running;
    }

    public void handleFileAttachment(com.basrikahveci.p2p.peer.network.message.FileAttachment fileAttachment, String outputPath, Connection connection) {
        if (isShutdown()) {
            LOGGER.warn("File attachment from {} ignored since not running", connection.getPeerName());
            return;
        }

        LOGGER.info("Handling file attachment: {} (size: {} bytes) from peer: {}", 
                fileAttachment.getFileName(), fileAttachment.getFileSize(), fileAttachment.getSenderPeerName());
        
        try {
            // Create received_files directory if it doesn't exist
            java.io.File directory = new java.io.File("received_files");
            if (!directory.exists()) {
                directory.mkdirs();
            }

            // Write file to disk
            java.io.FileOutputStream fos = new java.io.FileOutputStream(outputPath);
            fos.write(fileAttachment.getFileContent());
            fos.close();
            
            LOGGER.info("File saved successfully at: {}", new java.io.File(outputPath).getAbsolutePath());
        } catch (java.io.IOException e) {
            LOGGER.error("Error saving file attachment: {}", outputPath, e);
        }
    }

    public void sendFileToTarget(final String targetPeerName, final String filePath, final CompletableFuture<Void> futureToNotify) {
        if (isShutdown()) {
            futureToNotify.completeExceptionally(new RuntimeException("Peer is not running"));
            return;
        }

        try {
            // Read file from disk
            java.io.File file = new java.io.File(filePath);
            if (!file.exists()) {
                futureToNotify.completeExceptionally(new RuntimeException("File not found: " + filePath));
                return;
            }

            // Read file content into byte array
            byte[] fileContent = new byte[(int) file.length()];
            java.io.FileInputStream fis = new java.io.FileInputStream(file);
            fis.read(fileContent);
            fis.close();

            // Create FileAttachment message
            FileAttachment fileAttachment = new FileAttachment(file.getName(), fileContent, config.getPeerName());

            // Send to target peer
            Connection targetConnection = connectionService.getConnection(targetPeerName);
            if (targetConnection != null) {
                targetConnection.send(fileAttachment);
                LOGGER.info("File sent to {}: {} (size: {} bytes)", targetPeerName, file.getName(), fileContent.length);
                futureToNotify.complete(null);
            } else {
                futureToNotify.completeExceptionally(new RuntimeException("Not connected to peer: " + targetPeerName));
            }
        } catch (Exception e) {
            LOGGER.error("Error sending file to {}: {}", targetPeerName, filePath, e);
            futureToNotify.completeExceptionally(e);
        }
    }

}
