package com.ninetyduel.admin;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Plain SQL counts for the admin page. Days are Turkey days (Europe/Istanbul). Usernames only, no e-mails. */
@Service
@RequiredArgsConstructor
public class AdminStatsService {

    private static final String TODAY_START =
            "(date_trunc('day', now() at time zone 'Europe/Istanbul') at time zone 'Europe/Istanbul')";
    private static final String PREMIUM_USERS =
            "select distinct user_id from subscriptions where status in ('ACTIVE','GRACE_PERIOD') "
                    + "and (expires_at is null or expires_at > now())";

    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public Map<String, Object> stats() {
        Map<String, Object> out = new LinkedHashMap<>();

        out.put("today", jdbc.queryForMap(
                "select (select count(*) from users where created_at >= " + TODAY_START + ") as signups, "
                        + "(select count(*) from coupons where created_at >= " + TODAY_START + ") as coupons, "
                        + "(select count(distinct user_id) from coupons where created_at >= " + TODAY_START + ") as players"));

        out.put("totals", jdbc.queryForMap(
                "select (select count(*) from users) as users, "
                        + "(select count(*) from (" + PREMIUM_USERS + ") p) as premium, "
                        + "(select count(*) from leagues where league_type = 'PRIVATE') as private_leagues, "
                        + "(select count(*) from leagues where league_type = 'PUBLIC') as public_leagues, "
                        + "(select count(distinct user_id) from coupons where created_at >= now() - interval '7 days') as players_7d"));

        out.put("active", jdbc.queryForMap(
                "select count(*) filter (where last_seen_at >= " + TODAY_START + ") as today, "
                        + "count(*) filter (where last_seen_at >= now() - interval '7 days') as week, "
                        + "count(*) filter (where last_seen_at >= now() - interval '30 days') as month, "
                        + "count(*) filter (where last_seen_at >= now() - interval '7 days' and last_platform = 'ios') as ios_7d, "
                        + "count(*) filter (where last_seen_at >= now() - interval '7 days' and last_platform = 'android') as android_7d, "
                        + "count(*) filter (where last_seen_at >= now() - interval '7 days' and last_platform = 'web') as web_7d "
                        + "from users"));

        out.put("days", jdbc.queryForList(
                "with d as (select generate_series((now() at time zone 'Europe/Istanbul')::date - 13, "
                        + "(now() at time zone 'Europe/Istanbul')::date, interval '1 day')::date as day) "
                        + "select to_char(d.day, 'YYYY-MM-DD') as day, "
                        + "(select count(*) from users u where (u.created_at at time zone 'Europe/Istanbul')::date = d.day) as signups, "
                        + "(select count(*) from coupons c where (c.created_at at time zone 'Europe/Istanbul')::date = d.day) as coupons, "
                        + "(select count(distinct c.user_id) from coupons c where (c.created_at at time zone 'Europe/Istanbul')::date = d.day) as players "
                        + "from d order by d.day desc"));

        out.put("todayPlayers", jdbc.queryForList(
                "select u.username, count(*) as coupons, sum(c.stake_amount) as stake, "
                        + "to_char(min(c.created_at) at time zone 'Europe/Istanbul', 'HH24:MI') as first, "
                        + "to_char(max(c.created_at) at time zone 'Europe/Istanbul', 'HH24:MI') as last, "
                        + "(u.id in (" + PREMIUM_USERS + ")) as premium "
                        + "from coupons c join users u on u.id = c.user_id "
                        + "where c.created_at >= " + TODAY_START + " "
                        + "group by u.id, u.username order by coupons desc, last desc limit 200"));

        out.put("recentSignups", jdbc.queryForList(
                "select u.username, u.language, "
                        + "to_char(u.created_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as created, "
                        + "(select count(*) from coupons c where c.user_id = u.id) as coupons "
                        + "from users u order by u.created_at desc limit 20"));

        out.put("lastSeen", jdbc.queryForList(
                "select u.username, u.last_platform as platform, u.language, "
                        + "to_char(u.last_seen_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as seen, "
                        + "(u.id in (" + PREMIUM_USERS + ")) as premium "
                        + "from users u where u.last_seen_at is not null order by u.last_seen_at desc limit 50"));

        out.put("premiumUsers", jdbc.queryForList(
                "select u.username, s.platform, s.product_id as product, s.status, s.auto_renew, s.in_trial, s.environment, "
                        + "to_char(s.started_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD') as started, "
                        + "to_char(s.expires_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD') as expires "
                        + "from subscriptions s join users u on u.id = s.user_id "
                        + "where s.status in ('ACTIVE','GRACE_PERIOD','BILLING_RETRY') and s.replaced_by_id is null "
                        + "order by s.started_at desc nulls last limit 500"));

        out.put("languages", jdbc.queryForList(
                "select coalesce(language, '?') as language, count(*) as users from users group by 1 order by 2 desc"));

        List<Map<String, Object>> leagues = jdbc.queryForList(
                "select l.name, l.league_type as type, count(m.id) as members "
                        + "from leagues l left join league_members m on m.league_id = l.id "
                        + "where l.league_type in ('PRIVATE','PUBLIC') "
                        + "group by l.id, l.name, l.league_type order by members desc, l.id desc limit 15");
        out.put("topLeagues", leagues);
        return out;
    }
}
