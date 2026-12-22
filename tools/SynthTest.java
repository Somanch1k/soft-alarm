import ru.softalarm.*;
public class SynthTest { public static void main(String[] x) {
  for (String id : new String[]{"musicbox","harp","bowls","dawn","birds","ocean","brook","marimba","rain","brown"}) for (float p : new float[]{0.1f,1}) {
    Synth s=new Synth(id); float[] b=new float[2048]; double e=0,pk=0; int n=0; long t=System.nanoTime(); double[] win=new double[31];
    for(int k=0;k<30*44100/2048;k++){ s.render(b,2048,p); for(float v:b){ if(Float.isNaN(v)) throw new RuntimeException(id); e+=v*v; pk=Math.max(pk,Math.abs(v)); n++; win[n/44100]+=v*v; } }
    double mx=0; for(double w:win) mx=Math.max(mx,w/44100);
    System.out.printf("%-9s p=%.1f rms %.1f dB, loudest sec %.1f dB, peak %.2f, cpu %.1f%%%n",id,p,10*Math.log10(e/n),10*Math.log10(mx),pk,(System.nanoTime()-t)/1e9/30*100);
  } } }
