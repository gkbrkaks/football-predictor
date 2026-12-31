package com.ninetyduel.admin;

import com.ninetyduel.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Plain SQL numbers for the admin page, one method per tab. Days are Turkey days (Europe/Istanbul).
 * Usernames only: e-mails are searchable but never returned.
 */
@Service
@RequiredArgsConstructor
public class AdminStatsService {

    static final ZoneId TZ = ZoneId.of("Europe/Istanbul");
    private static final String LOCAL_DAY = "(%s at time zone 'Europe/Istanbul')::date";
    /** Users with Premium right now (any store environment, the same rule the app uses). */
    private static final String PREMIUM_USERS =
            "select distinct user_id from subscriptions where status in ('ACTIVE','GRACE_PERIOD') "
                    + "and (expires_at is null or expires_at > now())";
    /** Real store purchases only (test purchases from the store's sandbox are left out). */
    private static final String REAL = " (environment is null or environment <> 'SANDBOX') ";
    private static final String CURRENT_SUB = " status in ('ACTIVE','GRACE_PERIOD','BILLING_RETRY') and replaced_by_id is null ";

    private final JdbcTemplate jdbc;
    private final ApiFootballUsage apiUsage;

    /** A tab's time window: the last {@code days} Turkey days up to now, and the same length just before it. */
    record Range(int days, LocalDate startDay, LocalDate today, Timestamp start, Timestamp prevStart, LocalDate prevStartDay) {
        static Range of(int days) {
            int d = Math.max(1, Math.min(days, 365));
            LocalDate today = LocalDate.now(TZ);
            LocalDate s = today.minusDays(d - 1L);
            LocalDate ps = s.minusDays(d);
            return new Range(d, s, today, ts(s), ts(ps), ps);
        }
        private static Timestamp ts(LocalDate day) { return Timestamp.from(day.atStartOfDay(TZ).toInstant()); }
    }

    // ---------------------------------------------------------------- Genel bakış

    @Transactional(readOnly = true)
    public Map<String, Object> overview(int days) {
        Range r = Range.of(days);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("days", r.days());
        out.put("current", periodKpis(r.start(), null, Date.valueOf(r.startDay()), Date.valueOf(r.today().plusDays(1))));
        out.put("previous", periodKpis(r.prevStart(), r.start(), Date.valueOf(r.prevStartDay()), Date.valueOf(r.startDay())));
        out.put("now", jdbc.queryForMap(
                "select (select count(*) from users where deleted_at is null) as users, "
                        + "(select count(*) from user_activity_days where day = " + today() + ") as dau, "
                        + "(select count(distinct user_id) from user_activity_days where day > " + today() + " - 7) as wau, "
                        + "(select count(distinct user_id) from user_activity_days where day > " + today() + " - 30) as mau, "
                        + "(select count(distinct user_id) from subscriptions where" + CURRENT_SUB + "and" + REAL + "and not in_trial) as premium_paid, "
                        + "(select count(distinct user_id) from subscriptions where" + CURRENT_SUB + "and" + REAL + "and in_trial) as premium_trial, "
                        + "(select count(*) from support_messages where status = 'NEW') as support_new"));
        out.put("series", series(Math.max(r.days(), 14)));
        out.put("alerts", alerts());
        return out;
    }

    private Map<String, Object> periodKpis(Timestamp from, Timestamp to, Date fromDay, Date toDayExcl) {
        String upper = to == null ? "" : " and created_at < ?";
        List<Object> a = new ArrayList<>();
        // signups, players, coupons, new premium: four timestamp ranges; active: one day range
        for (int i = 0; i < 4; i++) { a.add(from); if (to != null) a.add(to); }
        a.add(fromDay); a.add(toDayExcl);
        return jdbc.queryForMap(
                "select (select count(*) from users where created_at >= ?" + upper + ") as signups, "
                        + "(select count(distinct user_id) from coupons where created_at >= ?" + upper + ") as players, "
                        + "(select count(*) from coupons where created_at >= ?" + upper + ") as coupons, "
                        + "(select count(distinct user_id) from subscriptions where created_at >= ?" + upper + " and" + REAL + ") as new_premium, "
                        + "(select count(distinct user_id) from user_activity_days where day >= ? and day < ?) as active",
                a.toArray());
    }

    /** One row per Turkey day, newest last. */
    private List<Map<String, Object>> series(int days) {
        return jdbc.queryForList(
                "with d as (select generate_series(" + today() + " - ?, " + today() + ", interval '1 day')::date as day) "
                        + "select to_char(d.day, 'YYYY-MM-DD') as day, "
                        + "(select count(*) from users u where " + local("u.created_at") + " = d.day) as signups, "
                        + "(select count(*) from user_activity_days a where a.day = d.day) as active, "
                        + "(select count(distinct c.user_id) from coupons c where " + local("c.created_at") + " = d.day) as players, "
                        + "(select count(*) from coupons c where " + local("c.created_at") + " = d.day) as coupons "
                        + "from d order by d.day", days - 1);
    }

    private List<Map<String, Object>> alerts() {
        List<Map<String, Object>> out = new ArrayList<>();
        Map<String, Object> m = jdbc.queryForMap(
                "select (select count(*) from support_messages where status = 'NEW') as support, "
                        + "(select count(*) from matches m where m.status in ('SCHEDULED','LIVE') "
                        + "  and m.kickoff_at < now() - interval '4 hours' "
                        + "  and exists (select 1 from coupon_selections s where s.match_id = m.id)) as stuck, "
                        + "(select count(*) from matches m where m.status = 'FINISHED' and m.updated_at < now() - interval '20 minutes' "
                        + "  and exists (select 1 from coupon_selections s where s.match_id = m.id and not s.scored)) as unsettled, "
                        + "(select count(*) from subscriptions where status in ('GRACE_PERIOD','BILLING_RETRY') "
                        + "  and replaced_by_id is null and" + REAL + ") as billing");
        if (num(m.get("support")) > 0) out.add(alert("info", num(m.get("support")) + " yeni destek mesajı var.", "support"));
        if (num(m.get("stuck")) > 0) out.add(alert("warn", num(m.get("stuck")) + " maç başlama saatinden 4 saat sonra hâlâ bitmemiş görünüyor (kuponlarda seçili).", "system"));
        if (num(m.get("unsettled")) > 0) out.add(alert("warn", num(m.get("unsettled")) + " bitmiş maçın kupon seçimleri henüz sonuçlanmadı.", "system"));
        if (num(m.get("billing")) > 0) out.add(alert("info", num(m.get("billing")) + " Premium üyenin ödemesinde sorun var (mağaza yeniden deniyor).", "premium"));
        Map<String, Object> af = apiUsage.usage();
        if (Boolean.TRUE.equals(af.get("configured")) && af.get("error") == null) {
            long used = Math.max(num(af.get("current")), num(af.get("usedNow")));
            long cap = num(af.get("budget")) > 0 ? num(af.get("budget")) : num(af.get("limit"));
            if (cap > 0 && used * 100 / cap >= 80) {
                out.add(alert("warn", "API-Football günlük isteklerin %" + (used * 100 / cap) + "'i kullanıldı.", "system"));
            }
        } else if (af.get("error") != null) {
            out.add(alert("warn", "API-Football kullanım bilgisi alınamadı: " + af.get("error"), "system"));
        }
        return out;
    }

    private static Map<String, Object> alert(String level, String text, String tab) {
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("level", level); a.put("text", text); a.put("tab", tab);
        return a;
    }

    // ---------------------------------------------------------------- Kullanıcılar

    private static final Map<String, String> USER_SORTS = Map.of(
            "created", "u.created_at desc",
            "seen", "u.last_seen_at desc nulls last",
            "coupons", "coupons desc, u.last_seen_at desc nulls last",
            "points", "points desc, u.last_seen_at desc nulls last",
            "level", "u.level desc, u.xp desc",
            "active", "active_days_30d desc, u.last_seen_at desc nulls last");

    @Transactional(readOnly = true)
    public Map<String, Object> users(String q, String premium, String platform, String language, String activity,
                                     String sort, int page) {
        StringBuilder where = new StringBuilder(" where u.deleted_at is null");
        List<Object> args = new ArrayList<>();
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            where.append(" and (lower(u.username) like ? escape '\\' or lower(u.email) like ? escape '\\' "
                    + "or lower(coalesce(u.display_name, '')) like ? escape '\\' or lower(coalesce(u.public_user_code, '')) like ? escape '\\')");
            for (int i = 0; i < 4; i++) args.add(like);
        }
        if ("yes".equals(premium)) where.append(" and u.id in (" + PREMIUM_USERS + ")");
        if ("no".equals(premium)) where.append(" and u.id not in (" + PREMIUM_USERS + ")");
        if (platform != null && Set.of("ios", "android", "web").contains(platform)) { where.append(" and u.last_platform = ?"); args.add(platform); }
        if ("none".equals(platform)) where.append(" and u.last_platform is null");
        if (language != null && language.matches("[a-z]{2}")) { where.append(" and u.language = ?"); args.add(language); }
        if ("active7".equals(activity)) where.append(" and u.last_seen_at >= now() - interval '7 days'");
        if ("inactive7".equals(activity)) where.append(" and (u.last_seen_at is null or u.last_seen_at < now() - interval '7 days')");
        if ("new7".equals(activity)) where.append(" and u.created_at >= now() - interval '7 days'");
        if ("nocoupon".equals(activity)) where.append(" and not exists (select 1 from coupons c where c.user_id = u.id)");

        int size = 50;
        int p = Math.max(0, page);
        long total = jdbc.queryForObject("select count(*) from users u" + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size); pageArgs.add(p * size);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select u.id, u.username, u.language, u.last_platform as platform, u.auth_provider as provider, u.level, "
                        + "to_char(u.created_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as created, "
                        + "to_char(u.last_seen_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as seen, "
                        + "(select count(*) from user_activity_days a where a.user_id = u.id and a.day > " + today() + " - 30) as active_days_30d, "
                        + "(select count(*) from coupons c where c.user_id = u.id) as coupons, "
                        + "(select count(*) from coupons c where c.user_id = u.id and c.status = 'SCORED' and c.total_points > 0) as won, "
                        + "(select coalesce(sum(c.total_points), 0) from coupons c where c.user_id = u.id) as points, "
                        + "(u.id in (" + PREMIUM_USERS + ")) as premium "
                        + "from users u" + where + " order by " + USER_SORTS.getOrDefault(sort, USER_SORTS.get("seen"))
                        + " limit ? offset ?", pageArgs.toArray());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("page", p);
        out.put("size", size);
        out.put("rows", rows);
        out.put("languages", jdbc.queryForList(
                "select coalesce(language, '?') as language, count(*) as users from users where deleted_at is null group by 1 order by 2 desc"));
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> user(long id) {
        List<Map<String, Object>> found = jdbc.queryForList(
                "select u.id, u.username, u.display_name, u.public_user_code as code, u.language, u.last_platform as platform, u.auth_provider as provider, "
                        + "u.level, u.xp, (u.deleted_at is not null) as deleted, "
                        + "to_char(u.created_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as created, "
                        + "to_char(u.last_seen_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as seen, "
                        + "u.push_coupons, u.push_credits, u.push_friends, u.push_leagues, u.push_following, "
                        + "(select count(*) from device_tokens t where t.user_id = u.id) as devices, "
                        + "(select string_agg(distinct lower(t.platform), ', ') from device_tokens t where t.user_id = u.id) as device_platforms, "
                        + "(select count(*) from friendships f where f.status = 'ACCEPTED' and (f.requester_id = u.id or f.addressee_id = u.id)) as friends, "
                        + "(select count(*) from user_follows f where f.followed_id = u.id) as followers, "
                        + "(select count(*) from user_follows f where f.follower_id = u.id) as following, "
                        + "(select count(*) from league_invitations i where i.inviter_id = u.id) as invites_sent, "
                        + "(select count(*) from league_invitations i where i.inviter_id = u.id and i.status = 'ACCEPTED') as invites_accepted, "
                        + "(u.id in (" + PREMIUM_USERS + ")) as premium "
                        + "from users u where u.id = ?", id);
        if (found.isEmpty()) throw new ApiException("Kullanıcı bulunamadı.", HttpStatus.NOT_FOUND);
        Map<String, Object> out = new LinkedHashMap<>(found.get(0));
        out.put("stats", jdbc.queryForMap(
                "select count(*) as coupons, "
                        + "count(*) filter (where c.status <> 'SCORED') as open, "
                        + "count(*) filter (where c.status = 'SCORED' and c.total_points > 0) as won, "
                        + "count(*) filter (where c.status = 'SCORED' and c.total_points = 0 and exists "
                        + "  (select 1 from coupon_selections s where s.coupon_id = c.id and s.settlement in ('LOST','HALF_LOST'))) as lost, "
                        + "coalesce(sum(c.total_points), 0) as points, coalesce(sum(c.stake_amount), 0) as staked, "
                        + "(select count(*) from user_activity_days a where a.user_id = ?) as active_days "
                        + "from coupons c where c.user_id = ?", id, id));
        out.put("activity", jdbc.queryForList(
                "select to_char(day, 'YYYY-MM-DD') as day from user_activity_days "
                        + "where user_id = ? and day > " + today() + " - 35 order by day", id)
                .stream().map(x -> x.get("day")).toList());
        out.put("leagues", jdbc.queryForList(
                "select l.name, l.league_type as type, m.role, "
                        + "to_char(m.joined_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD') as joined, "
                        + "(select w.balance from credit_wallets w where w.user_id = m.user_id and "
                        + "  (w.league_id = l.id or (w.league_id is null and w.league_type = l.league_type)) limit 1) as credits, "
                        + "(select count(*) from league_members x where x.league_id = l.id) as members "
                        + "from league_members m join leagues l on l.id = m.league_id where m.user_id = ? "
                        + "order by case l.league_type when 'GLOBAL' then 0 else 1 end, m.joined_at", id));
        out.put("coupons", jdbc.queryForList(
                "select c.id, to_char(c.created_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as created, "
                        + "coalesce(l.name, c.context) as league, c.stake_amount as stake, c.selections_count as selections, "
                        + "c.total_points as points, "
                        + "case when c.status <> 'SCORED' then 'OPEN' when c.total_points > 0 then 'WON' "
                        + "  when exists (select 1 from coupon_selections s where s.coupon_id = c.id and s.settlement in ('LOST','HALF_LOST')) then 'LOST' "
                        + "  else 'REFUND' end as outcome, "
                        + "(select string_agg(m.home_team || ' – ' || m.away_team || ': ' || coalesce(s.market_name, 'Maç Sonucu') "
                        + "   || ' ' || s.pick || coalesce(' (' || s.settlement || ')', ''), ' | ' order by m.kickoff_at) "
                        + "   from coupon_selections s join matches m on m.id = s.match_id where s.coupon_id = c.id) as picks "
                        + "from coupons c left join leagues l on l.id = c.league_id where c.user_id = ? "
                        + "order by c.created_at desc limit 30", id));
        out.put("credits", jdbc.queryForList(
                "select to_char(t.created_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as at, "
                        + "t.transaction_type as type, t.amount, t.balance_after as balance, coalesce(l.name, w.league_type) as league "
                        + "from credit_transactions t join credit_wallets w on w.id = t.wallet_id "
                        + "left join leagues l on l.id = t.league_id where t.user_id = ? order by t.created_at desc limit 30", id));
        out.put("subscriptions", jdbc.queryForList(
                "select platform, product_id as product, status, auto_renew, in_trial, environment, (replaced_by_id is not null) as replaced, "
                        + "to_char(started_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD') as started, "
                        + "to_char(expires_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD') as expires, "
                        + "to_char(updated_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as updated "
                        + "from subscriptions where user_id = ? order by created_at desc", id));
        out.put("support", jdbc.queryForList(
                "select id, category, message, status, to_char(created_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as created "
                        + "from support_messages where user_id = ? order by created_at desc limit 20", id));
        return out;
    }

    // ---------------------------------------------------------------- Büyüme

    @Transactional(readOnly = true)
    public Map<String, Object> growth(int days) {
        Range r = Range.of(days);
        Timestamp s = r.start();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("days", r.days());
        out.put("funnel", jdbc.queryForMap(
                "with u as (select id, " + local("created_at") + " as d from users where created_at >= ? and deleted_at is null) "
                        + "select count(*) as signups, "
                        + "count(*) filter (where exists (select 1 from coupons c where c.user_id = u.id)) as first_coupon, "
                        + "count(*) filter (where exists (select 1 from league_members m join leagues l on l.id = m.league_id "
                        + "  where m.user_id = u.id and l.league_type in ('PRIVATE','PUBLIC'))) as joined_league, "
                        + "count(*) filter (where u.d < " + today() + ") as d1_base, "
                        + "count(*) filter (where u.d < " + today() + " and exists (select 1 from user_activity_days a "
                        + "  where a.user_id = u.id and a.day = u.d + 1)) as d1, "
                        + "count(*) filter (where u.d + 7 <= " + today() + ") as d7_base, "
                        + "count(*) filter (where u.d + 7 <= " + today() + " and exists (select 1 from user_activity_days a "
                        + "  where a.user_id = u.id and a.day between u.d + 7 and u.d + 13)) as d7, "
                        + "count(*) filter (where exists (select 1 from subscriptions x where x.user_id = u.id and" + REAL + ")) as premium_started, "
                        + "count(*) filter (where exists (select 1 from subscriptions x where x.user_id = u.id and" + REAL + "and not x.in_trial)) as premium_paid "
                        + "from u", s));
        out.put("social", jdbc.queryForMap(
                "select (select count(*) from leagues where league_type = 'PRIVATE' and created_at >= ?) as private_created, "
                        + "(select count(*) from leagues where league_type = 'PUBLIC' and created_at >= ?) as public_created, "
                        + "(select count(*) from league_invitations where created_at >= ?) as invites_sent, "
                        + "(select count(*) from league_invitations where created_at >= ? and status = 'ACCEPTED') as invites_accepted, "
                        + "(select count(*) from friendships where created_at >= ?) as friend_requests, "
                        + "(select count(*) from friendships where created_at >= ? and status = 'ACCEPTED') as friends_accepted, "
                        + "(select count(*) from user_follows where created_at >= ?) as follows, "
                        + "(select round(avg(c), 1) from (select count(m.id) as c from leagues l "
                        + "  left join league_members m on m.league_id = l.id where l.league_type = 'PRIVATE' group by l.id) x) as avg_private_members",
                s, s, s, s, s, s, s));
        out.put("byLanguage", jdbc.queryForList(
                "select coalesce(language, '?') as language, count(*) as users from users "
                        + "where created_at >= ? and deleted_at is null group by 1 order by 2 desc", s));
        out.put("byPlatform", jdbc.queryForList(
                "select coalesce(last_platform, '?') as platform, count(*) as users from users "
                        + "where created_at >= ? and deleted_at is null group by 1 order by 2 desc", s));
        out.put("byProvider", jdbc.queryForList(
                "select auth_provider as provider, count(*) as users, "
                        + "count(*) filter (where exists (select 1 from coupons c where c.user_id = users.id)) as with_coupon "
                        + "from users where created_at >= ? and deleted_at is null group by 1 order by 2 desc", s));
        out.put("retention", jdbc.queryForList(
                "with u as (select id, " + local("created_at") + " as d from users where created_at >= now() - interval '63 days'), "
                        + "t as (select " + today() + " as t) "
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
        out.put("series", series(Math.max(r.days(), 14)));
        return out;
    }

    // ---------------------------------------------------------------- Oyun

    @Transactional(readOnly = true)
    public Map<String, Object> game(int days) {
        Range r = Range.of(days);
        Timestamp s = r.start();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("days", r.days());
        out.put("coupons", jdbc.queryForMap(
                "select count(*) as total, count(distinct c.user_id) as players, "
                        + "count(*) filter (where c.status <> 'SCORED') as open, "
                        + "count(*) filter (where c.status = 'SCORED' and c.total_points > 0) as won, "
                        + "count(*) filter (where c.status = 'SCORED' and c.total_points = 0 and exists "
                        + "  (select 1 from coupon_selections x where x.coupon_id = c.id and x.settlement in ('LOST','HALF_LOST'))) as lost, "
                        + "count(*) filter (where c.status = 'SCORED') as settled, "
                        + "round(avg(c.stake_amount)) as avg_stake, round(avg(c.selections_count), 1) as avg_selections, "
                        + "coalesce(sum(c.stake_amount), 0) as staked, coalesce(sum(c.total_points), 0) as points "
                        + "from coupons c where c.created_at >= ?", s));
        out.put("markets", jdbc.queryForList(
                "select coalesce(market_name, 'Maç Sonucu') as market, count(*) as picks, "
                        + "count(*) filter (where settlement in ('WON','HALF_WON')) as won, "
                        + "count(*) filter (where settlement in ('WON','HALF_WON','LOST','HALF_LOST')) as decided, "
                        + "round(avg(odds), 2) as avg_odds "
                        + "from coupon_selections where created_at >= ? group by 1 order by 2 desc limit 15", s));
        out.put("competitions", jdbc.queryForList(
                "select coalesce(m.competition_name, '?') as competition, m.competition_country as country, count(*) as picks, "
                        + "count(distinct s.match_id) as matches "
                        + "from coupon_selections s join matches m on m.id = s.match_id where s.created_at >= ? "
                        + "group by 1, 2 order by 3 desc limit 15", s));
        out.put("matches", jdbc.queryForList(
                "select m.home_team || ' – ' || m.away_team as match, coalesce(m.competition_name, '') as competition, "
                        + "to_char(m.kickoff_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as kickoff, m.status, count(*) as picks "
                        + "from coupon_selections s join matches m on m.id = s.match_id where s.created_at >= ? "
                        + "group by m.id order by 5 desc, m.kickoff_at desc limit 15", s));
        out.put("players", jdbc.queryForList(
                "select u.id, u.username, count(*) as coupons, "
                        + "count(*) filter (where c.status = 'SCORED' and c.total_points > 0) as won, "
                        + "coalesce(sum(c.total_points), 0) as points, (u.id in (" + PREMIUM_USERS + ")) as premium "
                        + "from coupons c join users u on u.id = c.user_id where c.created_at >= ? "
                        + "group by u.id, u.username order by points desc, coupons desc limit 20", s));
        out.put("leagues", jdbc.queryForList(
                "select l.name, l.league_type as type, "
                        + "(select count(*) from league_members m where m.league_id = l.id) as members, "
                        + "count(c.id) as coupons, count(distinct c.user_id) as players "
                        + "from leagues l left join coupons c on c.league_id = l.id and c.created_at >= ? "
                        + "where l.league_type in ('PRIVATE','PUBLIC') group by l.id, l.name, l.league_type "
                        + "order by coupons desc, members desc limit 20", s));
        out.put("today", jdbc.queryForList(
                "select u.id, u.username, count(*) as coupons, sum(c.stake_amount) as stake, "
                        + "to_char(min(c.created_at) at time zone 'Europe/Istanbul', 'HH24:MI') as first, "
                        + "to_char(max(c.created_at) at time zone 'Europe/Istanbul', 'HH24:MI') as last, "
                        + "(u.id in (" + PREMIUM_USERS + ")) as premium "
                        + "from coupons c join users u on u.id = c.user_id where " + local("c.created_at") + " = " + today()
                        + " group by u.id, u.username order by coupons desc, last desc limit 200"));
        out.put("series", series(Math.max(r.days(), 14)));
        return out;
    }

    // ---------------------------------------------------------------- Premium

    @Transactional(readOnly = true)
    public Map<String, Object> premium(int days) {
        Range r = Range.of(days);
        Timestamp s = r.start();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("days", r.days());
        out.put("summary", jdbc.queryForMap(
                "select (select count(*) from subscriptions where" + CURRENT_SUB + "and" + REAL + ") as active, "
                        + "(select count(*) from subscriptions where" + CURRENT_SUB + "and" + REAL + "and in_trial) as in_trial, "
                        + "(select count(*) from subscriptions where status in ('ACTIVE','GRACE_PERIOD') and not auto_renew and replaced_by_id is null and" + REAL + ") as cancelling, "
                        + "(select count(*) from subscriptions where status in ('GRACE_PERIOD','BILLING_RETRY') and replaced_by_id is null and" + REAL + ") as billing, "
                        + "(select count(distinct user_id) from subscriptions where created_at >= ? and" + REAL + ") as new_period, "
                        + "(select count(*) from subscriptions where status in ('EXPIRED','REVOKED') and updated_at >= ? and" + REAL + ") as ended_period, "
                        + "(select count(*) from subscriptions where created_at < now() - interval '8 days' and" + REAL + ") as trial_base, "
                        + "(select count(*) from subscriptions where created_at < now() - interval '8 days' and not in_trial and" + REAL + ") as trial_converted, "
                        + "(select count(*) from subscriptions where" + CURRENT_SUB + "and environment = 'SANDBOX') as sandbox_active",
                s, s));
        out.put("byProduct", jdbc.queryForList(
                "select product_id as product, platform, count(*) filter (where not in_trial) as paid, "
                        + "count(*) filter (where in_trial) as trial "
                        + "from subscriptions where" + CURRENT_SUB + "and" + REAL + "group by 1, 2 order by 3 desc"));
        out.put("active", jdbc.queryForList(
                "select u.id, u.username, s.platform, s.product_id as product, s.status, s.auto_renew, s.in_trial, s.environment, "
                        + "to_char(s.started_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD') as started, "
                        + "to_char(s.expires_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD') as expires "
                        + "from subscriptions s join users u on u.id = s.user_id where" + CURRENT_SUB.replace("status", "s.status").replace("replaced_by_id", "s.replaced_by_id")
                        + "order by (s.environment = 'SANDBOX') nulls first, s.started_at desc nulls last limit 500"));
        out.put("events", jdbc.queryForList(
                "select u.id, u.username, s.platform, s.product_id as product, s.status, s.auto_renew, s.in_trial, s.environment, "
                        + "to_char(s.updated_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as updated "
                        + "from subscriptions s join users u on u.id = s.user_id order by s.updated_at desc limit 30"));
        return out;
    }

    // ---------------------------------------------------------------- Sistem

    @Transactional(readOnly = true)
    public Map<String, Object> system() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("apiFootball", apiUsage.usage());
        out.put("data", jdbc.queryForMap(
                "select to_char(max(odds_fetched_at) at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as last_odds, "
                        + "to_char(max(updated_at) filter (where status = 'FINISHED') at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as last_result, "
                        + "to_char(max(updated_at) at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as last_update, "
                        + "count(*) filter (where status = 'LIVE') as live, "
                        + "count(*) filter (where status = 'SCHEDULED' and kickoff_at between now() and now() + interval '24 hours') as next24, "
                        + "count(*) filter (where status = 'SCHEDULED' and kickoff_at between now() and now() + interval '24 hours' "
                        + "  and odds_fetched_at is not null) as next24_odds, "
                        + "count(*) filter (where status = 'SCHEDULED' and kickoff_at > now()) as upcoming "
                        + "from matches"));
        out.put("stuck", jdbc.queryForList(
                "select m.home_team || ' – ' || m.away_team as match, coalesce(m.competition_name, '') as competition, m.status, "
                        + "to_char(m.kickoff_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as kickoff, "
                        + "(select count(*) from coupon_selections s where s.match_id = m.id and not s.scored) as open_picks "
                        + "from matches m where ((m.status in ('SCHEDULED','LIVE') and m.kickoff_at < now() - interval '4 hours') "
                        + "  or (m.status = 'FINISHED' and m.updated_at < now() - interval '20 minutes')) "
                        + "and exists (select 1 from coupon_selections s where s.match_id = m.id and not s.scored) "
                        + "order by m.kickoff_at limit 30"));
        out.put("push", jdbc.queryForList(
                "select lower(platform) as platform, count(*) as devices, count(distinct user_id) as users "
                        + "from device_tokens group by 1 order by 2 desc"));
        out.put("db", jdbc.queryForMap(
                "select pg_size_pretty(pg_database_size(current_database())) as size, "
                        + "(select count(*) from users) as users, (select count(*) from coupons) as coupons, "
                        + "(select count(*) from coupon_selections) as selections, (select count(*) from matches) as matches, "
                        + "(select count(*) from credit_transactions) as credit_transactions"));
        return out;
    }

    // ---------------------------------------------------------------- Destek

    @Transactional(readOnly = true)
    public List<Map<String, Object>> supportMessages() {
        return jdbc.queryForList(
                "select m.id, u.id as user_id, u.username, m.category, m.message, m.app_version, m.platform, m.language, m.status, m.emailed, "
                        + "to_char(m.created_at at time zone 'Europe/Istanbul', 'YYYY-MM-DD HH24:MI') as created "
                        + "from support_messages m join users u on u.id = m.user_id "
                        + "order by m.created_at desc limit 200");
    }

    @Transactional
    public void setSupportStatus(long id, String status) {
        if (!Set.of("NEW", "READ", "ANSWERED").contains(status)) {
            throw new ApiException("Geçersiz durum.", HttpStatus.BAD_REQUEST);
        }
        jdbc.update("update support_messages set status = ? where id = ?", status, id);
    }

    // ---------------------------------------------------------------- helpers

    private static String today() { return String.format(LOCAL_DAY, "now()"); }
    private static String local(String column) { return String.format(LOCAL_DAY, column); }
    private static long num(Object o) { return o instanceof Number n ? n.longValue() : 0L; }
}
