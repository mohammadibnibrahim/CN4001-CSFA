package com.csfa.csfa.ui;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.csfa.csfa.R;
import com.csfa.csfa.model.Payment;
import com.csfa.csfa.model.PaymentMethods;
import com.csfa.csfa.util.Money;
import com.csfa.csfa.util.Validators;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class PaymentAdapter extends ArrayAdapter<Payment> {

    private final boolean showStudent;
    private final SimpleDateFormat fmt = new SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.US);

    public PaymentAdapter(Context context, List<Payment> items, boolean showStudent) {
        super(context, 0, items);
        this.showStudent = showStudent;
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        View v = convertView != null ? convertView
                : LayoutInflater.from(getContext()).inflate(R.layout.item_payment, parent, false);
        Payment p = getItem(position);
        if (p == null) return v;

        ((TextView) v.findViewById(R.id.tv_amount)).setText(Money.formatPretty(p.getAmountMinor()));

        TextView student = v.findViewById(R.id.tv_student);
        student.setVisibility(showStudent ? View.VISIBLE : View.GONE);
        student.setText(p.getStudentName());

        String what = Payment.categoryLabel(p.getCategory()) + " · " + PaymentMethods.display(p.getMethod());
        ((TextView) v.findViewById(R.id.tv_what)).setText(what);

        String ref = PaymentMethods.isCash(p.getMethod())
                ? "Cash · No receipt reference"
                : PaymentMethods.referenceLabel(p.getMethod()) + ": " + p.referenceOrDash();
        ((TextView) v.findViewById(R.id.tv_ref)).setText(ref);

        TextView tvComment = v.findViewById(R.id.tv_comment);
        String comment = Validators.displayNote(p.getNote());
        if (comment.isEmpty()) {
            tvComment.setVisibility(View.GONE);
        } else {
            tvComment.setVisibility(View.VISIBLE);
            tvComment.setText("Comment: " + comment);
        }

        ((TextView) v.findViewById(R.id.tv_meta)).setText("Submitted " + fmt.format(new Date(p.getCreatedAt())));

        int bgRes;
        int fgRes;
        if (p.isVerified()) {
            bgRes = R.color.csfa_teal_light;
            fgRes = R.color.csfa_teal;
        } else if (p.isRejected()) {
            bgRes = R.color.csfa_rose_light;
            fgRes = R.color.csfa_rose;
        } else {
            bgRes = R.color.csfa_gold_light;
            fgRes = R.color.csfa_gold;
        }

        int fgColor = ContextCompat.getColor(getContext(), fgRes);
        int bgColor = ContextCompat.getColor(getContext(), bgRes);

        View bar = v.findViewById(R.id.view_status_bar);
        Drawable barDrawable = bar.getBackground().mutate();
        barDrawable.setTint(fgColor);

        TextView badge = v.findViewById(R.id.tv_status);
        Drawable badgeDrawable = badge.getBackground().mutate();
        badgeDrawable.setTint(bgColor);
        badge.setTextColor(fgColor);
        String rawStatus = p.getStatus();
        if (rawStatus == null || rawStatus.trim().isEmpty()) {
            rawStatus = Payment.ST_PENDING;
        }
        badge.setText(rawStatus.substring(0, 1) + rawStatus.substring(1).toLowerCase(Locale.US));

        return v;
    }
}
