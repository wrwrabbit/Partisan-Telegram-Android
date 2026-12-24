package org.telegram.messenger.partisan.voicechange;

import java.nio.ByteBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class RoundVideoVoiceChanger {
    private static final long DRAIN_TIMEOUT_MS = 2_000L;

    private final RealTimeVoiceChanger voiceChanger;
    private final CountDownLatch drainLatch = new CountDownLatch(1);
    private volatile boolean draining;
    private volatile boolean drainAborted;
    private byte[] pendingDrainedAudio;
    private int pendingDrainedOffset;

    private RoundVideoVoiceChanger(RealTimeVoiceChanger voiceChanger) {
        this.voiceChanger = voiceChanger;
    }

    public static RoundVideoVoiceChanger createIfNeeded(int account, int sampleRate) {
        RealTimeVoiceChanger changer = VoiceChangerUtils.createRealTimeVoiceChangerIfNeeded(
                account,
                VoiceChangeType.VIDEO_MESSAGE,
                sampleRate
        );
        if (changer == null) {
            return null;
        }
        return new RoundVideoVoiceChanger(changer);
    }

    public boolean isDraining() {
        return draining;
    }

    public void drainBeforeStop() {
        if (drainAborted) {
            return;
        }
        draining = true;
        voiceChanger.notifyWritingFinished();
        try {
            drainLatch.await(DRAIN_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void abortDrain() {
        drainAborted = true;
        if (!voiceChanger.isVoiceChangingFinished()) {
            voiceChanger.forceStop();
        }
        drainLatch.countDown();
    }

    public void stop() {
        if (!voiceChanger.isVoiceChangingFinished()) {
            voiceChanger.forceStop();
        }
        drainLatch.countDown();
    }

    public void processRecordedAudio(ByteBuffer buffer, int bytesRead) {
        voiceChanger.write(VoiceChangerUtils.getBytesFromByteBuffer(buffer, bytesRead));
        buffer.clear();
        byte[] changedVoice = voiceChanger.readBytesExactCount(bytesRead);
        if (changedVoice == null || changedVoice.length == 0) {
            buffer.put(new byte[bytesRead]);
        } else {
            buffer.put(changedVoice, 0, bytesRead);
        }
        buffer.rewind();
    }

    public boolean prepareDrainedChunk(int preferredChunkBytes, int bytesPerFrame) {
        if (pendingDrainedAudio != null) {
            return true;
        }
        byte[] drained = voiceChanger.readBytesExactCount(preferredChunkBytes);
        if (drained != null && drained.length >= bytesPerFrame) {
            pendingDrainedAudio = drained;
            pendingDrainedOffset = 0;
            return true;
        }
        if (voiceChanger.isVoiceChangingFinished() || drainAborted) {
            if (!drainAborted) {
                byte[] tail = voiceChanger.readAll();
                if (tail != null && tail.length >= bytesPerFrame) {
                    pendingDrainedAudio = tail;
                    pendingDrainedOffset = 0;
                    return true;
                }
            }
            drainLatch.countDown();
        }
        return false;
    }

    public int copyDrainedChunk(ByteBuffer destination, int maxChunkBytes, int bytesPerFrame) {
        destination.clear();
        if (pendingDrainedAudio == null) {
            return 0;
        }
        int remaining = pendingDrainedAudio.length - pendingDrainedOffset;
        int chunkBytes = Math.min(Math.min(destination.remaining(), maxChunkBytes), remaining);
        int framesRead = chunkBytes / bytesPerFrame;
        int alignedBytes = framesRead * bytesPerFrame;
        if (alignedBytes > 0) {
            destination.put(pendingDrainedAudio, pendingDrainedOffset, alignedBytes);
        }
        pendingDrainedOffset += alignedBytes;
        if (pendingDrainedAudio.length - pendingDrainedOffset < bytesPerFrame) {
            pendingDrainedAudio = null;
            pendingDrainedOffset = 0;
        }
        return alignedBytes;
    }
}
