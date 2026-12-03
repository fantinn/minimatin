package com.minimatin.launcher;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.AnimationSet;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LayoutAnimationController;
import android.view.animation.TranslateAnimation;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextClock;
import android.widget.TextView;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    static class App {
        final String label, key, pkg, cls;
        App(String l, String p, String c) { label = l; key = norm(l); pkg = p; cls = c; }
    }

    static String norm(String s) {
        String n = Normalizer.normalize(s, Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }

    private static final int FG = Color.parseColor("#EDEDED");
    private static final int DIM = Color.parseColor("#6B6B6B");
    private static final int LINE = Color.parseColor("#262626");

    private final List<App> all = new ArrayList<>();
    private final List<App> shown = new ArrayList<>();
    private Typeface light, thin;
    private ListView list;
    private EditText search;
    private View header;
    private TextView empty;
    private final Adapter adapter = new Adapter();

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { load(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        light = Typeface.create("sans-serif-light", Typeface.NORMAL);
        thin = Typeface.create("sans-serif-thin", Typeface.NORMAL);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setFitsSystemWindows(true);
        int side = dp(28);

        // relógio + data
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setPadding(side, dp(40), side, dp(12));
        TextClock clock = new TextClock(this);
        clock.setFormat24Hour("HH:mm");
        clock.setFormat12Hour("h:mm");
        clock.setTextColor(FG);
        clock.setTypeface(thin);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 64);
        clock.setIncludeFontPadding(false);
        TextClock date = new TextClock(this);
        date.setFormat24Hour("EEEE, d 'de' MMMM");
        date.setFormat12Hour("EEEE, d 'de' MMMM");
        date.setTextColor(DIM);
        date.setTypeface(light);
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        date.setLetterSpacing(0.04f);
        h.addView(clock);
        h.addView(date);
        View.OnClickListener openClock = new View.OnClickListener() {
            @Override public void onClick(View v) {
                tryStart(new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS), v);
            }
        };
        clock.setOnClickListener(openClock);
        header = h;
        root.addView(h);

        // lista
        FrameLayout mid = new FrameLayout(this);
        list = new ListView(this);
        list.setDivider(null);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        list.setVerticalScrollBarEnabled(false);
        list.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list.setVerticalFadingEdgeEnabled(true);
        list.setFadingEdgeLength(dp(40));
        list.setPadding(side, dp(8), side, dp(8));
        list.setClipToPadding(false);
        list.setAdapter(adapter);
        list.setLayoutAnimation(enterAnim());
        mid.addView(list, new FrameLayout.LayoutParams(-1, -1));

        empty = new TextView(this);
        empty.setText("nada por aqui");
        empty.setTextColor(DIM);
        empty.setTypeface(light);
        empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        mid.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        root.addView(mid, new LinearLayout.LayoutParams(-1, 0, 1f));

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                launch(shown.get(pos), v);
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + shown.get(pos).pkg));
                tryStart(i, v);
                return true;
            }
        });

        // busca
        View line = new View(this);
        line.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(1));
        lp.setMargins(side, 0, side, 0);
        root.addView(line, lp);

        search = new EditText(this);
        search.setBackground(null);
        search.setHint("buscar");
        search.setHintTextColor(DIM);
        search.setTextColor(FG);
        search.setTypeface(light);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setPadding(side, dp(18), side, dp(22));
        root.addView(search, new LinearLayout.LayoutParams(-1, -2));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b2, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b2, int c) { }
            @Override public void afterTextChanged(Editable e) { filter(); }
        });
        search.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int action, KeyEvent ev) {
                if (!shown.isEmpty()) launch(shown.get(0), list.getChildCount() > 0 ? list.getChildAt(0) : v);
                return true;
            }
        });
        search.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean f) {
                header.animate().alpha(f ? 0.35f : 1f).setDuration(220).start();
            }
        });

        setContentView(root);

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgReceiver, f);
        load();
    }

    private LayoutAnimationController enterAnim() {
        AnimationSet set = new AnimationSet(true);
        AlphaAnimation a = new AlphaAnimation(0f, 1f);
        TranslateAnimation t = new TranslateAnimation(0, 0, dp(18), 0);
        set.addAnimation(a);
        set.addAnimation(t);
        set.setDuration(320);
        set.setInterpolator(new DecelerateInterpolator(2f));
        LayoutAnimationController c = new LayoutAnimationController(set, 0.06f);
        c.setOrder(LayoutAnimationController.ORDER_NORMAL);
        return c;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // apertou Home estando no launcher: volta pro começo
        reset(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        list.scheduleLayoutAnimation();
        header.setAlpha(0f);
        header.setTranslationY(-dp(12));
        header.animate().alpha(1f).translationY(0).setDuration(380)
                .setInterpolator(new DecelerateInterpolator(2f)).start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        reset(false);
    }

    private void reset(boolean smooth) {
        if (search == null) return;
        if (search.length() > 0) search.setText("");
        search.clearFocus();
        hideKeyboard();
        if (smooth) list.smoothScrollToPosition(0); else list.setSelection(0);
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(pkgReceiver);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        reset(true); // launcher não fecha
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    private void launch(App a, View from) {
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        i.setClassName(a.pkg, a.cls);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        tryStart(i, from);
    }

    private void tryStart(Intent i, View from) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            Bundle opts = from == null ? null : ActivityOptions.makeScaleUpAnimation(
                    from, 0, 0, from.getWidth(), from.getHeight()).toBundle();
            startActivity(i, opts);
        } catch (Exception ignored) { }
    }

    private void load() {
        PackageManager pm = getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(i, 0);
        all.clear();
        String me = getPackageName();
        for (ResolveInfo r : ris) {
            if (me.equals(r.activityInfo.packageName)) continue;
            all.add(new App(String.valueOf(r.loadLabel(pm)).trim(),
                    r.activityInfo.packageName, r.activityInfo.name));
        }
        final Collator col = Collator.getInstance();
        col.setStrength(Collator.PRIMARY);
        Collections.sort(all, new Comparator<App>() {
            @Override public int compare(App a, App b) { return col.compare(a.label, b.label); }
        });
        filter();
    }

    private void filter() {
        String q = search == null ? "" : norm(search.getText().toString());
        shown.clear();
        if (q.isEmpty()) {
            shown.addAll(all);
        } else {
            List<App> rest = new ArrayList<>();
            for (App a : all) {
                if (a.key.startsWith(q) || a.key.contains(" " + q)) shown.add(a);
                else if (a.key.contains(q)) rest.add(a);
            }
            shown.addAll(rest);
        }
        adapter.notifyDataSetChanged();
        empty.setVisibility(shown.isEmpty() && !all.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private class Item extends TextView {
        Item(Context c) { super(c); }
        @Override public void setPressed(boolean p) {
            boolean was = isPressed();
            super.setPressed(p);
            if (p == was) return;
            animate().alpha(p ? 0.45f : 1f).translationX(p ? dp(6) : 0)
                    .setDuration(p ? 90 : 220).start();
        }
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int p) { return shown.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int pos, View v, ViewGroup parent) {
            Item t = (Item) v;
            if (t == null) {
                t = new Item(MainActivity.this);
                t.setTextColor(FG);
                t.setTypeface(light);
                t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
                t.setSingleLine(true);
                t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                t.setPadding(0, dp(11), 0, dp(11));
            }
            t.setAlpha(1f);
            t.setTranslationX(0);
            t.setText(shown.get(pos).label);
            return t;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
