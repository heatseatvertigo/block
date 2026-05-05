package com.focusblock.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.system.OsConstants;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.util.Arrays;

public class BlockVpnService extends VpnService implements Runnable {
    static final String ACTION_START = "com.focusblock.app.START";
    static final String ACTION_STOP = "com.focusblock.app.STOP";

    private static final String CHANNEL_ID = "focusblock_vpn";
    private static final int NOTIFICATION_ID = 42;
    private static final String VPN_ADDRESS = "10.111.0.2";
    private static final String VPN_DNS = "10.111.0.1";
    private static final String UPSTREAM_DNS = "1.1.1.1";

    private volatile boolean running;
    private ParcelFileDescriptor vpnInterface;
    private Thread worker;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopVpn();
            stopSelf();
            return START_NOT_STICKY;
        }

        startForeground(NOTIFICATION_ID, notification());
        startVpn();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        stopVpn();
        super.onDestroy();
    }

    private synchronized void startVpn() {
        if (running) {
            return;
        }

        try {
            Builder builder = new Builder()
                    .setSession("FocusBlock")
                    .addAddress(VPN_ADDRESS, 32)
                    .addDnsServer(VPN_DNS)
                    .addRoute(VPN_DNS, 32)
                    .allowFamily(OsConstants.AF_INET);

            vpnInterface = builder.establish();
            if (vpnInterface == null) {
                stopSelf();
                return;
            }

            running = true;
            worker = new Thread(this, "FocusBlockDnsVpn");
            worker.start();
        } catch (Exception e) {
            stopSelf();
        }
    }

    private synchronized void stopVpn() {
        running = false;
        if (worker != null) {
            worker.interrupt();
            worker = null;
        }
        closeVpnInterface();
        stopForeground(true);
    }

    @Override
    public void run() {
        byte[] packet = new byte[32767];
        try (FileInputStream in = new FileInputStream(vpnInterface.getFileDescriptor());
             FileOutputStream out = new FileOutputStream(vpnInterface.getFileDescriptor())) {
            while (running) {
                int length = in.read(packet);
                if (length > 0) {
                    byte[] response = handlePacket(packet, length);
                    if (response != null) {
                        out.write(response);
                    }
                }
            }
        } catch (IOException ignored) {
        } finally {
            closeVpnInterface();
        }
    }

    private byte[] handlePacket(byte[] packet, int length) {
        if (length < 28) {
            return null;
        }

        int version = (packet[0] >> 4) & 0x0f;
        int ihl = (packet[0] & 0x0f) * 4;
        if (version != 4 || ihl < 20 || length < ihl + 8) {
            return null;
        }

        int protocol = packet[9] & 0xff;
        if (protocol != 17) {
            return null;
        }

        int srcPort = readShort(packet, ihl);
        int dstPort = readShort(packet, ihl + 2);
        if (dstPort != 53) {
            return null;
        }

        int udpLength = readShort(packet, ihl + 4);
        int dnsOffset = ihl + 8;
        int dnsLength = Math.min(udpLength - 8, length - dnsOffset);
        if (dnsLength < 12) {
            return null;
        }

        byte[] dnsQuery = Arrays.copyOfRange(packet, dnsOffset, dnsOffset + dnsLength);
        String host = parseDnsName(dnsQuery);
        byte[] dnsResponse = BlockList.isBlockedHost(host)
                ? buildBlockedDnsResponse(dnsQuery)
                : forwardDns(dnsQuery);
        if (dnsResponse == null) {
            return null;
        }

        byte[] src = Arrays.copyOfRange(packet, 12, 16);
        byte[] dst = Arrays.copyOfRange(packet, 16, 20);
        return buildUdpResponse(dst, src, dstPort, srcPort, dnsResponse);
    }

    private byte[] forwardDns(byte[] dnsQuery) {
        try (DatagramSocket socket = new DatagramSocket()) {
            protect(socket);
            socket.setSoTimeout(2500);
            InetAddress upstream = InetAddress.getByName(UPSTREAM_DNS);
            DatagramPacket request = new DatagramPacket(dnsQuery, dnsQuery.length, upstream, 53);
            socket.send(request);

            byte[] buffer = new byte[1500];
            DatagramPacket response = new DatagramPacket(buffer, buffer.length);
            socket.receive(response);
            return Arrays.copyOf(response.getData(), response.getLength());
        } catch (IOException e) {
            return buildServerFailure(dnsQuery);
        }
    }

    private String parseDnsName(byte[] dns) {
        StringBuilder name = new StringBuilder();
        int offset = 12;
        while (offset < dns.length) {
            int labelLength = dns[offset++] & 0xff;
            if (labelLength == 0) {
                break;
            }
            if ((labelLength & 0xc0) != 0 || offset + labelLength > dns.length) {
                return "";
            }
            if (name.length() > 0) {
                name.append('.');
            }
            for (int i = 0; i < labelLength; i++) {
                name.append((char) (dns[offset++] & 0xff));
            }
        }
        return name.toString();
    }

    private byte[] buildBlockedDnsResponse(byte[] query) {
        int questionEnd = questionEnd(query);
        if (questionEnd <= 0) {
            return buildServerFailure(query);
        }

        ByteBuffer buffer = ByteBuffer.allocate(questionEnd + 16);
        buffer.put(query[0]).put(query[1]);
        buffer.putShort((short) 0x8180);
        buffer.putShort((short) 1);
        buffer.putShort((short) 1);
        buffer.putShort((short) 0);
        buffer.putShort((short) 0);
        buffer.put(query, 12, questionEnd - 12);
        buffer.putShort((short) 0xc00c);
        buffer.putShort((short) 1);
        buffer.putShort((short) 1);
        buffer.putInt(30);
        buffer.putShort((short) 4);
        buffer.putInt(0);
        return Arrays.copyOf(buffer.array(), buffer.position());
    }

    private byte[] buildServerFailure(byte[] query) {
        int questionEnd = questionEnd(query);
        if (questionEnd <= 0) {
            questionEnd = Math.min(query.length, 12);
        }
        byte[] response = Arrays.copyOf(query, questionEnd);
        response[2] = (byte) 0x81;
        response[3] = (byte) 0x82;
        response[6] = response[7] = response[8] = response[9] = response[10] = response[11] = 0;
        return response;
    }

    private int questionEnd(byte[] query) {
        int offset = 12;
        while (offset < query.length) {
            int labelLength = query[offset++] & 0xff;
            if (labelLength == 0) {
                return offset + 4 <= query.length ? offset + 4 : -1;
            }
            if ((labelLength & 0xc0) != 0 || offset + labelLength > query.length) {
                return -1;
            }
            offset += labelLength;
        }
        return -1;
    }

    private byte[] buildUdpResponse(byte[] srcIp, byte[] dstIp, int srcPort, int dstPort, byte[] payload) {
        int ipHeaderLength = 20;
        int udpHeaderLength = 8;
        int totalLength = ipHeaderLength + udpHeaderLength + payload.length;
        byte[] packet = new byte[totalLength];

        packet[0] = 0x45;
        packet[1] = 0;
        writeShort(packet, 2, totalLength);
        writeShort(packet, 4, 0);
        writeShort(packet, 6, 0);
        packet[8] = 64;
        packet[9] = 17;
        System.arraycopy(srcIp, 0, packet, 12, 4);
        System.arraycopy(dstIp, 0, packet, 16, 4);
        writeShort(packet, 10, checksum(packet, 0, ipHeaderLength));

        int udpOffset = ipHeaderLength;
        writeShort(packet, udpOffset, srcPort);
        writeShort(packet, udpOffset + 2, dstPort);
        writeShort(packet, udpOffset + 4, udpHeaderLength + payload.length);
        writeShort(packet, udpOffset + 6, 0);
        System.arraycopy(payload, 0, packet, udpOffset + udpHeaderLength, payload.length);
        return packet;
    }

    private int checksum(byte[] data, int offset, int length) {
        long sum = 0;
        for (int i = offset; i < offset + length; i += 2) {
            int high = data[i] & 0xff;
            int low = i + 1 < offset + length ? data[i + 1] & 0xff : 0;
            sum += (high << 8) + low;
            while ((sum & 0xffff0000L) != 0) {
                sum = (sum & 0xffffL) + (sum >> 16);
            }
        }
        return (int) (~sum) & 0xffff;
    }

    private int readShort(byte[] data, int offset) {
        return ((data[offset] & 0xff) << 8) | (data[offset + 1] & 0xff);
    }

    private void writeShort(byte[] data, int offset, int value) {
        data[offset] = (byte) ((value >> 8) & 0xff);
        data[offset + 1] = (byte) (value & 0xff);
    }

    private Notification notification() {
        createChannel();
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                open,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0
        );

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        return builder
                .setContentTitle("FocusBlock ativo")
                .setContentText("Bloqueando Instagram e X/Twitter")
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "FocusBlock VPN",
                NotificationManager.IMPORTANCE_LOW
        );
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.createNotificationChannel(channel);
        }
    }

    private void closeVpnInterface() {
        try {
            if (vpnInterface != null) {
                vpnInterface.close();
                vpnInterface = null;
            }
        } catch (IOException ignored) {
        }
    }
}
