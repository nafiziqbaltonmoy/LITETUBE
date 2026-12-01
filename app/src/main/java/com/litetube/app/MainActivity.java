package com.litetube.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private EditText box;
    private ListView list;
    private TextView status;
    private ProgressBar bar;
    private final List<Video> items = new ArrayList<>();
    private VideoAdapter adapter;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private String query = "";
    private int page = 1;
    private boolean loading = false;
    private boolean done = false;
    private int gen = 0;

    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("LiteTube");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#121212"));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setPadding(dp(this, 8), dp(this, 6), dp(this, 8), dp(this, 6));

        box = new EditText(this);
        box.setHint("Search videos");
        box.setHintTextColor(Color.GRAY);
        box.setTextColor(Color.WHITE);
        box.setSingleLine(true);
        box.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        top.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button go = new Button(this);
        go.setText("Search");
        top.addView(go, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(top);

        status = new TextView(this);
        status.setTextColor(Color.LTGRAY);
        status.setPadding(dp(this, 12), dp(this, 8), dp(this, 12), dp(this, 8));
        status.setVisibility(View.GONE);
        root.addView(status);

        bar = new ProgressBar(this);
        bar.setVisibility(View.GONE);
        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(this, 40)));

        list = new ListView(this);
        list.setDivider(null);
        adapter = new VideoAdapter();
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doSearch(); }
        });
        box.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent e) {
                doSearch();
                return true;
            }
        });
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                Video vid = items.get(pos);
                Intent i = new Intent(MainActivity.this, PlayerActivity.class);
                i.putExtra("id", vid.id);
                i.putExtra("title", vid.title);
                i.putExtra("author", vid.author);
                startActivity(i);
            }
        });
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(AbsListView v, int s) {}
            @Override public void onScroll(AbsListView v, int first, int visible, int total) {
                if (total > 0 && first + visible >= total - 3 && !query.isEmpty()) fetch();
            }
        });

        restart("");
    }

    private void doSearch() {
        String q = box.getText().toString().trim();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(box.getWindowToken(), 0);
        restart(q);
    }

    private void restart(String q) {
        gen++;
        query = q;
        page = 1;
        done = false;
        loading = false;
        items.clear();
        adapter.notifyDataSetChanged();
        status.setVisibility(View.GONE);
        fetch();
    }

    private void fetch() {
        if (loading || done) return;
        loading = true;
        bar.setVisibility(View.VISIBLE);
        final int g = gen;
        final String q = query;
        final int pg = page;
        final Context ctx = getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String path = q.isEmpty()
                            ? "/api/v1/trending"
                            : "/api/v1/search?type=video&page=" + pg + "&q=" + URLEncoder.encode(q, "UTF-8");
                    final List<Video> r = Api.parseList(Api.get(ctx, path));
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (g != gen || isFinishing()) return;
                            loading = false;
                            bar.setVisibility(View.GONE);
                            if (q.isEmpty() || r.isEmpty()) done = true;
                            items.addAll(r);
                            page++;
                            adapter.notifyDataSetChanged();
                            if (items.isEmpty()) showStatus("No videos found.");
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (g != gen || isFinishing()) return;
                            loading = false;
                            bar.setVisibility(View.GONE);
                            if (items.isEmpty()) {
                                showStatus("Couldn't load videos (" + e.getMessage()
                                        + ").\nCheck your internet, or pick another server in Menu → Settings.");
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private void showStatus(String s) {
        status.setText(s);
        status.setVisibility(View.VISIBLE);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu m) {
        m.add(0, 1, 0, "Refresh");
        m.add(0, 2, 1, "Settings");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem it) {
        if (it.getItemId() == 1) {
            restart(query);
            return true;
        }
        if (it.getItemId() == 2) {
            showSettings();
            return true;
        }
        return super.onOptionsItemSelected(it);
    }

    private void showSettings() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = dp(this, 16);
        l.setPadding(p, p, p, 0);

        TextView t = new TextView(this);
        t.setText("Server (Invidious address)");
        l.addView(t);

        final EditText inst = new EditText(this);
        inst.setSingleLine(true);
        inst.setText(Prefs.instance(this));
        l.addView(inst);

        final CheckBox compat = new CheckBox(this);
        compat.setText("Compatibility mode (needed on old Android)");
        compat.setChecked(Prefs.compat(this));
        l.addView(compat);

        TextView hint = new TextView(this);
        hint.setText("If videos don't load, try another public Invidious server or your own. "
                + "Compatibility mode skips certificate checks because Android 5 doesn't know modern certificate authorities.");
        hint.setTextSize(12);
        l.addView(hint);

        new AlertDialog.Builder(this)
                .setTitle("Settings")
                .setView(l)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Prefs.setInstance(MainActivity.this, inst.getText().toString());
                        Prefs.setCompat(MainActivity.this, compat.isChecked());
                        restart(query);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private final class VideoAdapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int pos, View v, ViewGroup parent) {
            Holder h;
            if (v == null) {
                Context c = MainActivity.this;
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(dp(c, 8), dp(c, 6), dp(c, 8), dp(c, 6));

                h = new Holder();
                h.img = new ImageView(c);
                h.img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                h.img.setBackgroundColor(Color.parseColor("#2A2A2A"));
                row.addView(h.img, new LinearLayout.LayoutParams(dp(c, 160), dp(c, 90)));

                LinearLayout col = new LinearLayout(c);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(dp(c, 10), 0, 0, 0);

                h.title = new TextView(c);
                h.title.setTextColor(Color.WHITE);
                h.title.setTextSize(15);
                h.title.setTypeface(Typeface.DEFAULT_BOLD);
                h.title.setMaxLines(3);
                h.title.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(h.title);

                h.meta = new TextView(c);
                h.meta.setTextColor(Color.GRAY);
                h.meta.setTextSize(12);
                h.meta.setPadding(0, dp(c, 4), 0, 0);
                col.addView(h.meta);

                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.setTag(h);
                v = row;
            } else {
                h = (Holder) v.getTag();
            }
            Video vid = items.get(pos);
            h.title.setText(vid.title);
            h.meta.setText(vid.meta());
            Img.load(MainActivity.this, vid.thumb, h.img);
            return v;
        }
    }

    private static final class Holder {
        ImageView img;
        TextView title;
        TextView meta;
    }
}
