package com.yingjian.feiyi.ui;

import android.graphics.Bitmap;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.yingjian.feiyi.R;
import com.yingjian.feiyi.databinding.ItemLocalWorkBinding;
import com.yingjian.feiyi.feature.craft.CraftWorks;
import com.yingjian.feiyi.feature.craft.CraftWorks.SavedWork;
import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;

final class LocalWorksAdapter extends ListAdapter<SavedWork, LocalWorksAdapter.Card> {
    private static final ExecutorService IMAGES = Executors.newFixedThreadPool(2);
    private static final LruCache<SavedWork, Bitmap> THUMBNAILS = new LruCache<>(8 * 1024 * 1024) {
        @Override protected int sizeOf(SavedWork work, Bitmap image) { return image.getAllocationByteCount(); }
    };
    private final Consumer<SavedWork> open;

    LocalWorksAdapter(Consumer<SavedWork> open) {
        super(new DiffUtil.ItemCallback<>() {
            @Override public boolean areItemsTheSame(@NonNull SavedWork first, @NonNull SavedWork second) {
                return first.file().equals(second.file());
            }
            @Override public boolean areContentsTheSame(@NonNull SavedWork first, @NonNull SavedWork second) {
                return first.equals(second);
            }
        });
        this.open = open;
    }

    @NonNull @Override public Card onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Card(ItemLocalWorkBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Card card, int position) {
        card.cancelThumbnail();
        SavedWork work = getItem(position);
        card.bound = work;
        card.views.name.setText(work.title());
        card.views.date.setText(work.date());
        card.itemView.setOnClickListener(view -> open.accept(work));
        Bitmap cached = THUMBNAILS.get(work);
        if (cached != null) {
            card.views.thumbnail.setImageBitmap(cached);
            return;
        }
        card.views.thumbnail.setImageResource(R.drawable.ic_my_works);
        var target = new WeakReference<>(card);
        card.loading = IMAGES.submit(() -> {
            Bitmap thumbnail = CraftWorks.decodeImage(work.file(), 480);
            if (thumbnail == null) return;
            THUMBNAILS.put(work, thumbnail);
            Card current = target.get();
            if (current == null) return;
            current.views.thumbnail.post(() -> {
                if (work.equals(current.bound)) current.views.thumbnail.setImageBitmap(thumbnail);
            });
        });
    }

    @Override public void onViewRecycled(@NonNull Card card) {
        card.cancelThumbnail();
        card.views.thumbnail.setImageDrawable(null);
        super.onViewRecycled(card);
    }

    static final class Card extends RecyclerView.ViewHolder {
        final ItemLocalWorkBinding views;
        SavedWork bound;
        Future<?> loading;

        Card(ItemLocalWorkBinding views) {
            super(views.getRoot());
            this.views = views;
        }

        void cancelThumbnail() {
            if (loading != null) loading.cancel(false);
            loading = null;
            bound = null;
        }
    }
}
