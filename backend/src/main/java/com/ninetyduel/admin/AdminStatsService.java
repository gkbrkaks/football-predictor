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
    private final ApiFootballUsage apiUsage;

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

        out.put("retention", jdbc.queryForList(
                "with u as (select id, (created_at at time zone 'Europe/Istanbul')::date as d from users "
                        + "where created_at >= now() - interval '63 days'), "
                        + "t as (select (now() at time zone 'Europe/Istanbul')::date as t) "
                        + "select to_char(date_trunc('week', u.d), 'YYYY-MM-DD') as week, count(*) as users, "
                        + "count(*) filter (where u.d + 1 <= t.t) as d1_base, "
                        + "count(*) filter (where u.d + 1 <= t.t and exists (select 1 from user_activity_days a "
                        + "  where a.user_id = u.id and a.day = u.d + 1)) as d1, "
                        + "count(*) filter (where u.d + 7 <= t.t) as d7_base, "
                        + "count(*) filter (where u.d + 7 <= t.t and exists (select 1 from user_activity_days a "
                        + "  where a.user_id = u.id and a.day between u.d + 7 and u.d + 13)) as d7, "
                        + "count(*) filter (where u.d + 30 <= t.t) as d30_base, "
                        + "count(*) filter (where u.d + 30 <= t.t and exists (select 1 from user_activity_days a "
                        + "  where a.user_id = u.id and a.day between u.d + 30 and u.d + 59)) as d30 "
                        + "from u, t group by 1 order by 1 desc"));

        out.put("growth", jdbc.queryForMap(
                "select (select count(*) from users where created_at >= now() - interval '30 days') as new_users, "
                        + "(select count(distinct u.id) from users u join league_members m on m.user_id = u.id "
                        + "  join leagues l on l.id = m.league_id where l.league_type in ('PRIVATE','PUBLIC') "
                        + "  and u.created_at >= now() - interval '30 days' "
                        + "  and m.joined_at <= u.created_at + interval '1 day') as joined_league_first_day, "
                        + "(select count(*) from leagues where league_type = 'PRIVATE' and created_at >= now() - interval '30 days') as private_created, "
                        + "(select count(*) from leagues where league_type = 'PUBLIC' and created_at >= now() - interval '30 days') as public_created, "
                        + "(select round(avg(c), 1) from (select count(m.id) as c from leagues l "
                        + "  left join league_members m on m.league_id = l.id where l.league_type = 'PRIVATE' group by l.id) x) as avg_private_members"));

        String real = " and (environment is null or environment <> 'SANDBOX')";
        out.put("premiumMoves", jdbc.queryForMap(
                "select (select count(distinct user_id) from subscriptions where created_at >= now() - interval '30 days'" + real + ") as new_30d, "
                        + "(select count(*) from subscriptions where status = 'ACTIVE' and in_trial and replaced_by_id is null" + real + ") as in_trial, "
                        + "(select count(*) from subscriptions where status in ('ACTIVE','GRACE_PERIOD') and not auto_renew "
                        + "  and replaced_by_id is null" + real + ") as cancelling, "
                        + "(select count(*) from subscriptions where status in ('EXPIRED','REVOKED') "
                        + "  and updated_at >= now() - interval '30 days'" + real + ") as ended_30d"));

        out.put("premiumEvents", jdbc.queryForList(
                "select u.username, s.platform, s.product_id as product, s.status, s.auto_renew, s.in_trial, s.environment, "
                        + "to_char(s.updated_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as updated "
                        + "from subscriptions s join users u on u.id = s.user_id order by s.updated_at desc limit 20"));

        out.put("couponResults", jdbc.queryForMap(
                "select count(*) as total, "
                        + "count(*) filter (where c.status <> 'SCORED') as open, "
                        + "count(*) filter (where c.status = 'SCORED' and c.total_points > 0) as won, "
                        + "count(*) filter (where c.status = 'SCORED' and c.total_points = 0 and exists "
                        + "  (select 1 from coupon_selections s where s.coupon_id = c.id and s.settlement = 'LOST')) as lost, "
                        + "count(*) filter (where c.status = 'SCORED') as settled "
                        + "from coupons c where c.created_at >= now() - interval '30 days'"));

        out.put("markets", jdbc.queryForList(
                "select coalesce(market_name, 'Maç Sonucu') as market, count(*) as picks, "
                        + "count(*) filter (where settlement in ('WON','HALF_WON')) as won, "
                        + "count(*) filter (where settlement in ('WON','HALF_WON','LOST','HALF_LOST')) as decided "
                        + "from coupon_selections where created_at >= now() - interval '30 days' "
                        + "group by 1 order by 2 desc limit 12"));

        out.put("apiFootball", apiUsage.usage());

        List<Map<String, Object>> leagues = jdbc.queryForList(
                "select l.name, l.league_type as type, count(m.id) as members "
                        + "from leagues l left join league_members m on m.league_id = l.id "
                        + "where l.league_type in ('PRIVATE','PUBLIC') "
                        + "group by l.id, l.name, l.league_type order by members desc, l.id desc limit 15");
        out.put("topLeagues", leagues);
        return out;
    }

    /** Up to 20 users whose username or e-mail contains {@code q}, with a short summary of each. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> searchUsers(String q) {
        String like = "%" + q.trim().toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return jdbc.queryForList(
                "select u.username, u.language, u.last_platform as platform, "
                        + "to_char(u.created_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as created, "
                        + "to_char(u.last_seen_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as seen, "
                        + "(select count(*) from user_activity_days a where a.user_id = u.id and a.day >= current_date - 30) as active_days_30d, "
                        + "(select count(*) from coupons c where c.user_id = u.id) as coupons, "
                        + "(select count(*) from coupons c where c.user_id = u.id and c.status = 'SCORED' and c.total_points > 0) as won, "
                        + "(select coalesce(sum(c.total_points), 0) from coupons c where c.user_id = u.id) as points, "
                        + "(select w.balance from credit_wallets w where w.user_id = u.id and w.league_type = 'GLOBAL' limit 1) as global_credits, "
                        + "(select string_agg(l.name || case when l.league_type = 'PUBLIC' then ' (açık)' else '' end, ', ' order by l.name) "
                        + "  from league_members m join leagues l on l.id = m.league_id "
                        + "  where m.user_id = u.id and l.league_type in ('PRIVATE','PUBLIC')) as leagues, "
                        + "(select s.status || ' · ' || s.product_id || coalesce(' · ' || to_char(s.expires_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD'), '') "
                        + "  || case when s.environment = 'SANDBOX' then ' · test' else '' end "
                        + "  from subscriptions s where s.user_id = u.id order by s.updated_at desc limit 1) as premium "
                        + "from users u where lower(u.username) like ? escape '\\' or lower(u.email) like ? escape '\\' "
                        + "order by u.last_seen_at desc nulls last, u.created_at desc limit 20",
                like, like);
    }

    /** Last 100 "Bize yazın" messages, newest first (username only, no e-mail). */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> supportMessages() {
        return jdbc.queryForList(
                "select m.id, u.username, m.category, m.message, m.app_version, m.platform, m.language, m.status, m.emailed, "
                        + "to_char(m.created_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as created "
                        + "from support_messages m join users u on u.id = m.user_id "
                        + "order by m.created_at desc limit 100");
    }

    @Transactional
    public void setSupportStatus(long id, String status) {
        if (!java.util.Set.of("NEW", "READ", "ANSWERED").contains(status)) {
            throw new com.ninetyduel.exception.ApiException("Geçersiz durum.", org.springframework.http.HttpStatus.BAD_REQUEST);
        }
        jdbc.update("update support_messages set status = ? where id = ?", status, id);
    }
}
