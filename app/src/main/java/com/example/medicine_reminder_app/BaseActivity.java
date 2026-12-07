package com.example.medicine_reminder_app;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public abstract class BaseActivity extends AppCompatActivity {
    protected static final int NAV_HOME = 0;
    protected static final int NAV_ADD = 1;
    protected static final int NAV_HISTORY = 2;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    protected void applyInsets() {
        View root = findViewById(R.id.main);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return windowInsets;
        });
    }

    protected void setupBottomNavigation(int activeItem) {
        int[] itemIds = {R.id.navHome, R.id.navAdd, R.id.navHistory};
        int[] surfaceIds = {R.id.navHomeSurface, R.id.navAddSurface, R.id.navHistorySurface};
        int[] iconIds = {R.id.navHomeIcon, R.id.navAddIcon, R.id.navHistoryIcon};
        int[] labelIds = {R.id.navHomeLabel, R.id.navAddLabel, R.id.navHistoryLabel};
        int[] dotIds = {R.id.navHomeDot, R.id.navAddDot, R.id.navHistoryDot};

        for (int index = 0; index < itemIds.length; index++) {
            boolean selected = index == activeItem;
            LinearLayout surface = findViewById(surfaceIds[index]);
            ImageView icon = findViewById(iconIds[index]);
            TextView label = findViewById(labelIds[index]);
            View dot = findViewById(dotIds[index]);
            int color = ContextCompat.getColor(this, selected ? R.color.primary_teal : R.color.text_secondary);

            surface.setBackgroundResource(selected ? R.drawable.bg_nav_selected : Color.TRANSPARENT);
            float density = getResources().getDisplayMetrics().density;
            surface.setTranslationY(selected ? -2f * density : 0f);
            icon.setColorFilter(color);
            label.setTextColor(color);
            label.setTypeface(null, selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            dot.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
        }

        findViewById(R.id.navHome).setOnClickListener(view -> openScreen(MainActivity.class));
        findViewById(R.id.navAdd).setOnClickListener(view -> openScreen(AddMedicineActivity.class));
        findViewById(R.id.navHistory).setOnClickListener(view -> openScreen(HistoryActivity.class));
    }

    private void openScreen(Class<?> target) {
        if (getClass().equals(target)) return;
        Intent intent = new Intent(this, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
}
