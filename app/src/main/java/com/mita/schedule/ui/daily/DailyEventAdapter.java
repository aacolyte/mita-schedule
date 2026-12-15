package com.mita.schedule.ui.daily;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.mita.schedule.R;
import com.mita.schedule.databinding.ItemDailyEventBinding;
import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.ui.common.TimeFormatter;

import java.util.Objects;

public final class DailyEventAdapter
        extends ListAdapter<DailyEvent, DailyEventAdapter.EventViewHolder> {

    public interface Listener {

        void onEventClicked(@NonNull DailyEvent event);

        void onEnabledChanged(@NonNull DailyEvent event, boolean enabled);
    }

    private static final DiffUtil.ItemCallback<DailyEvent> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<DailyEvent>() {
                @Override
                public boolean areItemsTheSame(@NonNull DailyEvent oldItem,
                                               @NonNull DailyEvent newItem) {
                    return oldItem.getId() == newItem.getId();
                }

                @Override
                public boolean areContentsTheSame(@NonNull DailyEvent oldItem,
                                                  @NonNull DailyEvent newItem) {
                    return oldItem.equals(newItem);
                }
            };

    private final Listener listener;

    public DailyEventAdapter(@NonNull Listener listener) {
        super(DIFF_CALLBACK);
        this.listener = Objects.requireNonNull(listener, "listener must not be null");
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        return getItem(position).getId();
    }

    @NonNull
    @Override
    public EventViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemDailyEventBinding binding = ItemDailyEventBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new EventViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull EventViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    final class EventViewHolder extends RecyclerView.ViewHolder {

        private final ItemDailyEventBinding binding;

        EventViewHolder(@NonNull ItemDailyEventBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull DailyEvent event) {
            Context context = binding.getRoot().getContext();
            String timeRange = TimeFormatter.formatRange(
                    context, event.getStartTime(), event.getEndTime());
            binding.textTitle.setText(event.getTitle());
            binding.textTimeRange.setText(timeRange);
            binding.getRoot().setContentDescription(context.getString(
                    R.string.event_item_content_description, event.getTitle(), timeRange));

            binding.switchEnabled.setOnCheckedChangeListener(null);
            binding.switchEnabled.setChecked(event.isEnabled());
            int switchDescription = event.isEnabled()
                    ? R.string.switch_disable_content_description
                    : R.string.switch_enable_content_description;
            binding.switchEnabled.setContentDescription(
                    context.getString(switchDescription, event.getTitle()));
            binding.switchEnabled.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked != event.isEnabled()) {
                    listener.onEnabledChanged(event, isChecked);
                }
            });

            binding.getRoot().setOnClickListener(v -> listener.onEventClicked(event));
        }
    }
}
