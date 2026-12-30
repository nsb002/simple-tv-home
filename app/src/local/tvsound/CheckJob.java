package local.tvsound;
import android.app.job.*;
import android.content.*;
/** Every 15 minutes, starts the service again if something stopped it. */
public class CheckJob extends JobService {
  static void schedule(Context c) {
    JobScheduler js = c.getSystemService(JobScheduler.class);
    if (js.getPendingJob(1) != null) return;
    js.schedule(new JobInfo.Builder(1, new ComponentName(c, CheckJob.class))
        .setPeriodic(15 * 60 * 1000L).setPersisted(true).build());
  }
  @Override public boolean onStartJob(JobParameters p) { TvService.start(this); return false; }
  @Override public boolean onStopJob(JobParameters p) { return false; }
}
