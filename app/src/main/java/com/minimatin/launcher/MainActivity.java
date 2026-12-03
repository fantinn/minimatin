package com.minimatin.launcher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends Activity {

    static class App {
        final String label, pkg, cls;
        App(String l, String p, String c) { label = l; pkg = p; cls = c; }
        @Override public String toString() { return label; }
    }

    private final List<App> apps = new ArrayList<>();
    private ArrayAdapter<App> adapter;

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { load(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ListView list = new ListView(this);
        list.setBackgroundColor(Color.BLACK);
        list.setDivider(null);
        list.setVerticalScrollBarEnabled(false);
        int pad = dp(24);
        list.setPadding(pad, dp(48), pad, dp(48));
        list.setClipToPadding(false);

        adapter = new ArrayAdapter<App>(this, 0, apps) {
            @Override
            public View getView(int pos, View v, ViewGroup parent) {
                TextView t = (TextView) v;
                if (t == null) {
                    t = new TextView(MainActivity.this);
                    t.setTextColor(Color.WHITE);
                    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
                    t.setPadding(0, dp(10), 0, dp(10));
                }
                t.setText(getItem(pos).label);
                return t;
            }
        };
        list.setAdapter(adapter);

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                App a = apps.get(pos);
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.addCategory(Intent.CATEGORY_LAUNCHER);
                i.setClassName(a.pkg, a.cls);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                try { startActivity(i); } catch (Exception ignored) { }
            }
        });

        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + apps.get(pos).pkg));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { startActivity(i); } catch (Exception ignored) { }
                return true;
            }
        });

        setContentView(list);

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgReceiver, f);
        load();
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(pkgReceiver);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() { /* launcher: ignore back */ }

    private void load() {
        PackageManager pm = getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(i, 0);
        apps.clear();
        String me = getPackageName();
        for (ResolveInfo r : ris) {
            if (me.equals(r.activityInfo.packageName)) continue;
            apps.add(new App(String.valueOf(r.loadLabel(pm)),
                    r.activityInfo.packageName, r.activityInfo.name));
        }
        final Collator col = Collator.getInstance();
        col.setStrength(Collator.PRIMARY);
        Collections.sort(apps, new Comparator<App>() {
            @Override public int compare(App a, App b) { return col.compare(a.label, b.label); }
        });
        adapter.notifyDataSetChanged();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
