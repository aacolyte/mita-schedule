package com.mita.schedule.ui.calendar;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.mita.schedule.R;
import com.mita.schedule.databinding.ItemEffectiveEventBinding;
import com.mita.schedule.domain.model.EffectiveEvent;
import com.mita.schedule.domain.model.EffectiveSource;
import com.mita.schedule.ui.common.TimeFormatter;

import java.util.Objects;

public final class EffectiveEventAdapter
        extends ListAdapter<EffectiveEvent, EffectiveEventAdapter.EventViewHolder> {

    public interface Listener {

        void onEventClicked(@NonNull EffectiveEvent event);
    }

    private static final DiffUtil.ItemCallback<EffectiveEvent> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<EffectiveEvent>() {
                @Override
                public boolean areItemsTheSame(@NonNull EffectiveEvent oldItem,
                                               @NonNull EffectiveEvent newItem) {
                    return oldItem.getSource() == newItem.getSource()
                            && oldItem.getSourceId() == newItem.getSourceId()
                            && oldItem.getDate().equals(newItem.getDate())
                            && oldItem.getStartTime().equals(newItem.getStartTime())
                            && oldItem.getEndTime().equals(newItem.getEndTime());
                }

                @Override
                public boolean areContentsTheSame(@NonNull EffectiveEvent oldItem,
                                                  @NonNull EffectiveEvent newItem) {
                    return oldItem.equals(newItem);
                }
            };

    private final Listener listener;

    public EffectiveEventAdapter(@NonNull Listener listener) {
        super(DIFF_CALLBACK);
        this.listener = Objects.requireNonNull(listener, "listener must not be null");
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        return stableId(getItem(position));
    }

    @NonNull
    @Override
    public EventViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemEffectiveEventBinding binding = ItemEffectiveEventBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new EventViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull EventViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    private static long stableId(@NonNull EffectiveEvent event) {
        long result = event.getSource() == EffectiveSource.OVERRIDE ? 1L : 0L;
        result = 31L * result + event.getDate().toEpochDay();
        result = 31L * result + event.getSourceId();
        result = 31L * result + event.getStartTime().toSecondOfDay();
        result = 31L * result + event.getEndTime().toSecondOfDay();
        return result;
    }

    final class EventViewHolder extends RecyclerView.ViewHolder {

        private final ItemEffectiveEventBinding binding;

        EventViewHolder(@NonNull ItemEffectiveEventBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull EffectiveEvent event) {
            Context context = binding.getRoot().getContext();
            binding.textTitle.setText(event.getTitle());
            binding.textTimeRange.setText(TimeFormatter.formatRange(
                    context, event.getStartTime(), event.getEndTime()));

            boolean isOverride = event.getSource() == EffectiveSource.OVERRIDE;
            binding.chipSource.setText(isOverride
                    ? R.string.source_override
                    : R.string.source_daily);
            binding.getRoot().setClickable(isOverride);
            binding.getRoot().setFocusable(isOverride);
            if (isOverride) {
                binding.getRoot().setOnClickListener(v -> listener.onEventClicked(event));
            } else {
                binding.getRoot().setOnClickListener(null);
            }
        }
    }
}
