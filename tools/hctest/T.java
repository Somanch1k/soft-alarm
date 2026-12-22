package ru.hctest;
import android.health.connect.*; import android.health.connect.datatypes.*; import java.time.*; import java.util.*; import android.health.connect.datatypes.Record;
/** Только для эмулятора: пишет выдуманные ночи в Health Connect. */
public class T extends android.app.Activity { protected void onCreate(android.os.Bundle b){ super.onCreate(b); List<Record> l=new ArrayList<>(); Random r=new Random(3); Metadata m=new Metadata.Builder().build();
 for(int d=9;d>=0;d--){ Instant s=LocalDate.now().minusDays(d+1).atTime(23,10+r.nextInt(40)).atZone(ZoneId.systemDefault()).toInstant(), t=s; List<SleepSessionRecord.Stage> g=new ArrayList<>(); List<HeartRateRecord.HeartRateSample> h=new ArrayList<>();
  int cyc=4+(d%3==0?1:0); for(int c=0;c<cyc;c++) for(int[] x:new int[][]{{4,18+r.nextInt(15)},{5,Math.max(5,34-c*9)},{4,16+r.nextInt(9)},{6,9+c*7},{1,1+r.nextInt(5)}}){ Instant e=t.plusSeconds(x[1]*60); g.add(new SleepSessionRecord.Stage(t,e,x[0])); t=e; }
  for(Instant i=s;i.isBefore(t);i=i.plusSeconds(120)) h.add(new HeartRateRecord.HeartRateSample((long)(55+6*Math.sin(i.getEpochSecond()/2600.0)+r.nextInt(4)),i));
  if(t.isAfter(Instant.now())) continue; l.add(new SleepSessionRecord.Builder(m,s,t).setStages(g).build()); l.add(new HeartRateRecord.Builder(m,s,t,h).build()); l.add(new HeartRateVariabilityRmssdRecord.Builder(m,s.plusSeconds(9000),48+r.nextInt(15)).build()); }
 getSystemService(HealthConnectManager.class).insertRecords(l,getMainExecutor(),new android.os.OutcomeReceiver<InsertRecordsResponse,HealthConnectException>(){ public void onResult(InsertRecordsResponse x){ android.util.Log.i("HCT","ok "+x.getRecords().size()); finish(); } public void onError(HealthConnectException e){ android.util.Log.i("HCT","err",e); } }); } }
