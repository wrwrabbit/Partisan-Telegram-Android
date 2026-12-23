package org.telegram.messenger.partisan.voicechange;

import org.webrtc.audio.JavaAudioDeviceModule;

import java.nio.ByteBuffer;

public class CallVoiceChangerProcessor implements JavaAudioDeviceModule.AudioRecordSamplesProcessor {
    private final int accountNum;
    private RealTimeVoiceChanger voiceChanger;
    private byte[] emptyBytes;

    public CallVoiceChangerProcessor(int accountNum) {
        this.accountNum = accountNum;
    }

    @Override
    public void onStartRecording(int sampleRate) {
        voiceChanger = VoiceChangerUtils.createRealTimeVoiceChangerIfNeeded(
                accountNum,
                VoiceChangeType.CALL,
                sampleRate
        );
    }

    @Override
    public void onAudioSamples(ByteBuffer byteBuffer, int bytesRead) {
        RealTimeVoiceChanger changer = voiceChanger;
        if (changer == null) {
            return;
        }
        if (bytesRead > 0) {
            changer.write(VoiceChangerUtils.getBytesFromByteBuffer(byteBuffer, bytesRead));
        }
        byteBuffer.clear();
        byte[] changedVoice = changer.readBytesExactCount(bytesRead);
        if (changedVoice == null || changedVoice.length == 0) {
            if (emptyBytes == null || emptyBytes.length != bytesRead) {
                emptyBytes = new byte[bytesRead];
            }
            byteBuffer.put(emptyBytes);
        } else {
            byteBuffer.put(changedVoice, 0, bytesRead);
        }
    }

    @Override
    public void onStopRecording() {
        if (voiceChanger != null) {
            voiceChanger.notifyWritingFinished();
            voiceChanger = null;
        }
    }
}
