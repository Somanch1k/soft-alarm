import android.media.*;
import java.nio.*;
/** Замер громкости записей на устройстве: app_process со списком файлов. */
public class Loud { public static void main(String[] a) throws Exception { for (String f : a) {
  MediaExtractor x = new MediaExtractor(); x.setDataSource(f); MediaFormat m = x.getTrackFormat(0); x.selectTrack(0);
  MediaCodec c = MediaCodec.createDecoderByType(m.getString(MediaFormat.KEY_MIME)); c.configure(m, null, null, 0); c.start();
  int sr = m.getInteger(MediaFormat.KEY_SAMPLE_RATE), ch = m.getInteger(MediaFormat.KEY_CHANNEL_COUNT); double[] w = new double[2000]; double e = 0, pk = 0; long n = 0; boolean in = true; MediaCodec.BufferInfo b = new MediaCodec.BufferInfo();
  while (true) {
    if (in) { int i = c.dequeueInputBuffer(5000); if (i >= 0) { int s = x.readSampleData(c.getInputBuffer(i), 0); if (s < 0) { c.queueInputBuffer(i, 0, 0, 0, 4); in = false; } else { c.queueInputBuffer(i, 0, s, x.getSampleTime(), 0); x.advance(); } } }
    int o = c.dequeueOutputBuffer(b, 5000);
    if (o >= 0) { ShortBuffer q = c.getOutputBuffer(o).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
      while (q.hasRemaining()) { double v = q.get() / 32768.0; e += v * v; pk = Math.max(pk, Math.abs(v)); w[(int) (n / ch / sr)] += v * v; n++; }
      c.releaseOutputBuffer(o, false); if ((b.flags & 4) != 0) break; } }
  int sec = (int) (n / ch / sr); double[] d = new double[sec]; for (int i = 0; i < sec; i++) d[i] = 10 * Math.log10(w[i] / sr / ch + 1e-12); int lead = 0, tail = 0; while (d[lead] < -55) lead++; while (d[sec - 1 - tail] < -55) tail++;
  double[] t = d.clone(); java.util.Arrays.sort(t);
  System.out.printf("%s ch=%d sr=%d %ds rms %.1f peak %.1f  p10 %.1f p50 %.1f p95 %.1f  first10s %.1f  silence %d/%d%n", f.replaceAll(".*/", ""), ch, sr, sec, 10 * Math.log10(e / n), 20 * Math.log10(pk), t[sec / 10], t[sec / 2], t[sec * 95 / 100], java.util.Arrays.stream(d, 0, 10).average().getAsDouble(), lead, tail);
  c.release(); x.release(); } System.exit(0); } }
