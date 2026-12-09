package com.example.playon.ui.route;

import androidx.annotation.StringRes;

import com.example.playon.R;
import com.example.playon.data.RouteResult;

/** Pesan untuk setiap kegagalan membuat rute. */
public final class RouteErrors {

    private RouteErrors() {
    }

    @StringRes
    public static int message(RouteResult.Error error) {
        if (error == null) {
            return R.string.route_error_failed;
        }
        switch (error) {
            case NO_KEY:
                return R.string.route_error_no_key;
            case OFFLINE:
                return R.string.route_error_offline;
            case QUOTA:
                return R.string.route_error_quota;
            case RATE_LIMIT:
                return R.string.route_error_rate_limit;
            case NOT_FOUND:
                return R.string.route_error_not_found;
            default:
                return R.string.route_error_failed;
        }
    }
}
