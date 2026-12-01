package com.litetube.app;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.VideoView;

import java.util.ArrayList;
import java.util.List;

public class PlayerActivity extends Activity {

    private VideoView video;
    private FrameLayout holder;
    private LinearLayout info;
    private TextView titleView, authorView, statusView;
    private Spinner quality;
    private ProgressBar spinner;
    private MediaController controller;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private List<Api.Stream> streams = new ArrayList<>();
    private int current = -1;
    private int resumeAt = 0;
    private boolean destroyed = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (getActionBar() != null) getActionBar().hide();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#121212"));

        holder = new FrameLayout(this);
        holder.setBackgroundColor(Color.BLACK);

        video = new VideoView(this);
        holder.addView(video, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));

        spinner = new ProgressBar(this);
        holder.addView(spinner, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        root.addView(holder);

        info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        int p = MainActivity.dp(this, 12);
        info.setPadding(p, p, p, p);

        titleView = new TextView(this);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(18);
        titleView.setText(getIntent().getStringExtra("title"));
        info.addView(titleView);

        authorView = new TextView(this);
        authorView.setTextColor(Color.GRAY);
        authorView.setPadding(0, MainActivity.dp(this, 4), 0, MainActivity.dp(this, 12));
        authorView.setText(getIntent().getStringExtra("author"));
        info.addView(authorView);

        TextView qLabel = new TextView(this);
        qLabel.setTextColor(Color.LTGRAY);
        qLabel.setText("Quality");
        info.addView(qLabel);

        quality = new Spinner(this);
        info.addView(quality);

        statusView = new TextView(this);
        statusView.setTextColor(Color.parseColor("#FF8A80"));
        statusView.setPadding(0, MainActivity.dp(this, 12), 0, 0);
        info.addView(statusView);

        root.addView(info, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);

        controller = new MediaController(this);
        controller.setAnchorView(holder);
        video.setMediaController(controller);

        video.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer mp) {
                spinner.setVisibility(View.GONE);
                if (resumeAt > 0) video.seekTo(resumeAt);
                video.start();
            }
        });
        video.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                spinner.setVisibility(View.GONE);
                statusView.setText("Couldn't play this video. Try another quality, or another server in Settings.");
                return true;
            }
        });

        applyLayout();
        loadDetails(getIntent().getStringExtra("id"));
    }

    private void loadDetails(final String id) {
        final android.content.Context ctx = getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final Api.Details d = Api.details(ctx, id);
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (destroyed) return;
                            onDetails(d);
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (destroyed) return;
                            spinner.setVisibility(View.GONE);
                            statusView.setText("Couldn't load video (" + e.getMessage() + ").");
                        }
                    });
                }
            }
        }).start();
    }

    private void onDetails(Api.Details d) {
        streams = d.streams;
        if (d.title != null && !d.title.isEmpty()) titleView.setText(d.title);
        if (d.author != null && !d.author.isEmpty()) authorView.setText(d.author);

        List<String> labels = new ArrayList<>();
        int def = 0;
        for (int i = 0; i < streams.size(); i++) {
            labels.add(streams.get(i).label);
            if (streams.get(i).itag == 18) def = i; // 360p: smooth on old tablets
        }
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        quality.setAdapter(ad);
        quality.setSelection(def);
        current = def;
        quality.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (pos == current) return;
                current = pos;
                resumeAt = video.getCurrentPosition();
                play(pos);
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
        play(def);
    }

    private void play(int idx) {
        statusView.setText("");
        spinner.setVisibility(View.VISIBLE);
        try {
            String url = streams.get(idx).url;
            if (Prefs.compat(this)) url = Proxy.wrap(url);
            video.setVideoURI(Uri.parse(url));
        } catch (Exception e) {
            spinner.setVisibility(View.GONE);
            statusView.setText("Couldn't start playback: " + e.getMessage());
        }
    }

    private void applyLayout() {
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        if (land) {
            info.setVisibility(View.GONE);
            holder.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        } else {
            info.setVisibility(View.VISIBLE);
            int w = getResources().getDisplayMetrics().widthPixels;
            holder.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, w * 9 / 16));
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        applyLayout();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (video != null) {
            resumeAt = video.getCurrentPosition();
            video.pause();
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        if (video != null) video.stopPlayback();
        super.onDestroy();
    }
}
