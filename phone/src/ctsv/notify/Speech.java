package ctsv.notify;

import android.content.Intent;
import android.media.AudioFormat;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Log;

import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;

/** Turns the microphone sound from the car into words, on the phone itself when the phone can do that. */
final class Speech {
    private final Listener app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private SpeechRecognizer rec;
    private ParcelFileDescriptor[] pipe;
    private OutputStream out;
    private int id = -1;
    private boolean sentFinal;

    private String lastPartial = "";

    private final StringBuilder done = new StringBuilder();

    Speech(Listener app) {
        this.app = app;
    }

    void start(final int newId, final int rate) {
        main.post(new Runnable() {
            public void run() {
                stopLocked();
                synchronized (Speech.this) {
                    id = newId;
                }
                sentFinal = false;
                lastPartial = "";
                done.setLength(0);
                try {
                    pipe = ParcelFileDescriptor.createPipe();
                    synchronized (Speech.this) {
                        out = new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]);
                    }
                } catch (IOException e) {
                    answer(newId, "", true, "pipe: " + e);
                    return;
                }
                rec = SpeechRecognizer.isOnDeviceRecognitionAvailable(app) ? SpeechRecognizer.createOnDeviceSpeechRecognizer(app)
                        : SpeechRecognizer.createSpeechRecognizer(app);
                rec.setRecognitionListener(new Rl(newId, rec));
                Intent in = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault().toLanguageTag())
                        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                        .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipe[0])
                        .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                        .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                        .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, rate)
                        .putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
                        .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                        .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L);
                try {
                    rec.startListening(in);
                    Log.i(Server.TAG, "speech " + newId + " started (" + rate + " Hz)");
                } catch (Exception e) {
                    answer(newId, "", true, "start: " + e);
                }
            }
        });
    }

    void audio(int forId, byte[] pcm) {
        OutputStream o;
        synchronized (this) {
            o = forId == id ? out : null;
        }
        if (o == null) return;
        try {
            o.write(pcm);
        } catch (IOException e) {
            Log.i(Server.TAG, "speech audio: " + e);
        }
    }

    void end(final int forId) {
        main.post(new Runnable() {
            public void run() {
                if (forId != id) return;
                closeOut();
            }
        });
    }

    void cancel(final int forId) {
        main.post(new Runnable() {
            public void run() {
                if (forId == id) stopLocked();
            }
        });
    }

    private void closeOut() {
        synchronized (this) {
            try {
                if (out != null) out.close();
            } catch (IOException ignored) {
            }
            out = null;
        }
    }

    private void stopLocked() {
        closeOut();
        if (rec != null) {
            try {
                rec.destroy();
            } catch (Exception ignored) {
            }
        }
        rec = null;
        try {
            if (pipe != null) pipe[0].close();
        } catch (IOException ignored) {
        }
        pipe = null;
        id = -1;
    }

    private String all(String current) {
        String c = current == null ? "" : current.trim();
        if (done.length() == 0) return c;
        return c.isEmpty() ? done.toString() : done + " " + c;
    }

    private void answer(int forId, String text, boolean fin, String why) {
        try {
            JSONObject j = new JSONObject().put("t", "stt").put("id", forId).put("text", text).put("final", fin);
            if (why != null) j.put("why", why);
            app.server.broadcast(null, j.toString(), null);
        } catch (Exception e) {
            Log.w(Server.TAG, "speech answer: " + e);
        }
        if (fin && why != null) Log.i(Server.TAG, "speech " + forId + " ended: " + why);
    }

    private final class Rl implements RecognitionListener {
        final int forId;
        final SpeechRecognizer mine;

        Rl(int forId, SpeechRecognizer mine) {
            this.forId = forId;
            this.mine = mine;
        }

        private boolean current() {
            return mine == rec && forId == id;
        }

        private String first(Bundle b) {
            ArrayList<String> r = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            return r == null || r.isEmpty() ? "" : r.get(0);
        }

        public void onPartialResults(Bundle b) {
            if (!current()) return;
            String t = first(b);
            if (!t.isEmpty()) lastPartial = t;
            answer(forId, all(lastPartial), false, null);
        }

        public void onResults(Bundle b) {
            if (!current() || sentFinal) return;
            sentFinal = true;
            String t = first(b);
            answer(forId, all(t.isEmpty() ? lastPartial : t), true, null);
            stopLocked();
        }

        public void onError(int error) {
            if (!current() || sentFinal) return;
            sentFinal = true;
            String sofar = all(lastPartial);
            if (!sofar.isEmpty()) answer(forId, sofar, true, null);
            else answer(forId, "", true, "error " + error);
            stopLocked();
        }

        public void onReadyForSpeech(Bundle b) {
        }

        public void onBeginningOfSpeech() {
        }

        public void onRmsChanged(float v) {
        }

        public void onBufferReceived(byte[] b) {
        }

        public void onEndOfSpeech() {
        }

        public void onEvent(int t, Bundle b) {
        }

        public void onSegmentResults(Bundle b) {
            if (!current()) return;
            String t = first(b);
            if (!t.isEmpty()) {
                if (done.length() > 0) done.append(' ');
                done.append(t.trim());
            }
            lastPartial = "";
            answer(forId, all(""), false, null);
        }

        public void onEndOfSegmentedSession() {
            if (!current() || sentFinal) return;
            sentFinal = true;
            answer(forId, all(lastPartial), true, null);
            stopLocked();
        }
    }
}
