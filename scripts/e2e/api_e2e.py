"""
End-to-end API test against a running backend on PostgreSQL with FOOTBALL_DATA_PROVIDER=mock.

  psql -f scripts/e2e/seed.sql          # PG* env vars select the database
  E2E_BASE_URL=http://localhost:8080 E2E_INTERNAL_KEY=... python3 scripts/e2e/api_e2e.py

Never run it against production: it creates users, coupons and leagues and finishes matches.
"""
import json, os, subprocess, sys, time, urllib.request, urllib.error
B = os.environ.get("E2E_BASE_URL", "http://localhost:8080")
KEY = os.environ.get("E2E_INTERNAL_KEY", "e2e-key")
PASS, FAIL = [], []

def call(method, path, body=None, token=None, headers=None):
    h = {"Content-Type": "application/json"}
    if token: h["Authorization"] = "Bearer " + token
    if headers: h.update(headers)
    data = json.dumps(body).encode() if body is not None else (b"" if method == "POST" else None)
    req = urllib.request.Request(B + path, data=data, method=method, headers=h)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            raw = r.read().decode()
            return r.status, (json.loads(raw) if raw else None)
    except urllib.error.HTTPError as e:
        raw = e.read().decode()
        try: return e.code, json.loads(raw) if raw else None
        except Exception: return e.code, raw

def check(name, cond, detail=""):
    (PASS if cond else FAIL).append(name)
    print(("  OK   " if cond else "  FAIL ") + name + ("" if cond else f"  -> {str(detail)[:300]}"))

def sql(q):
    # connection from the standard PGHOST / PGPORT / PGUSER / PGPASSWORD / PGDATABASE variables
    return subprocess.run(["psql", "-v", "ON_ERROR_STOP=1", "-tAc", q], capture_output=True, text=True).stdout.strip()

def register(name):
    s, r = call("POST", "/api/auth/register", {"username": name, "email": f"{name}@e2e.dev", "password": "secret123", "ageConfirmed": True})
    check(f"register {name}", s == 200 and r.get("token"), (s, r))
    return r["token"], r["user"]["id"]

print("== Auth")
s, r = call("POST", "/api/auth/register", {"username": "noage", "email": "noage@e2e.dev", "password": "secret123"})
check("register without 18+ rejected (400)", s == 400, (s, r))
t1, u1 = register("ali")
t2, u2 = register("ayse")
t3, u3 = register("cem")
s, r = call("POST", "/api/auth/register", {"username": "ali2", "email": "ALI@e2e.dev", "password": "secret123", "ageConfirmed": True})
check("duplicate e-mail (different case) rejected", s in (400, 409), (s, r))
s, r = call("POST", "/api/auth/login", {"email": "ali@e2e.dev", "password": "secret123"})
check("login ok", s == 200 and r.get("token"), (s, r))
s, r = call("POST", "/api/auth/login", {"email": "ali@e2e.dev", "password": "wrong"})
check("login wrong password -> 401", s == 401, (s, r))
s, r = call("GET", "/api/auth/me", token=t1)
check("me: disclaimer not accepted yet", s == 200 and r.get("disclaimerAccepted") is False, (s, r))
s, _ = call("POST", "/api/account/disclaimer", token=t1)
s2, r = call("GET", "/api/auth/me", token=t1)
check("disclaimer accepted", s == 204 and r.get("disclaimerAccepted") is True, (s, r))
s, r = call("GET", "/api/home/summary")
check("protected endpoint without token -> 401/403", s in (401, 403), s)

print("== Matches & odds")
s, matches = call("GET", "/api/matches?status=SCHEDULED", token=t1)
ids = [m["id"] for m in matches] if s == 200 else []
check("match list returns seeded matches with odds", s == 200 and 204 in ids and all(m.get("mlOdds") for m in matches), (s, ids))
s, r = call("GET", "/api/matches/204/odds", token=t1)
check("match odds detail", s == 200 and r, (s, str(r)[:200]))
s, home = call("GET", "/api/home/summary", token=t1)
check("home summary", s == 200 and home["global"]["joined"], (s, home))

print("== Global coupon")
s, c0 = call("GET", "/api/credits/global", token=t1)
bal0 = c0.get("balance", c0.get("credits")) if isinstance(c0, dict) else None
check("credits endpoint", s == 200 and bal0 is not None, (s, c0))
sel = lambda mid, oc, odds: {"matchId": mid, "selectionKey": f"Bet365|Match Winner||{oc}", "odds": odds}
s, r = call("POST", "/api/coupons/global", {"stakeAmount": 50, "selections": [sel(204, "home", 2.10)]}, t1)
check("stake below 100 rejected", s == 400, (s, r))
s, r = call("POST", "/api/coupons/global", {"stakeAmount": 100, "selections": [sel(204, "home", 1.50)]}, t1)
check("changed odds -> 409", s == 409, (s, r))
s, r = call("POST", "/api/coupons/global", {"stakeAmount": 100, "selections": [{"matchId": 204, "selectionKey": "Bet365|Fake||home", "odds": 2.10}]}, t1)
check("unknown selection rejected", s in (400, 404, 409), (s, r))
s, r = call("POST", "/api/coupons/global", {"stakeAmount": 999999, "selections": [sel(204, "home", 2.10)]}, t1)
check("stake above balance rejected", s in (400, 409, 422), (s, r))
s, cw = call("POST", "/api/coupons/global", {"stakeAmount": 100, "selections": [sel(204, "home", 2.10)]}, t1)
check("ali: winning single coupon (GS 1)", s == 200, (s, cw))
s, cl = call("POST", "/api/coupons/global", {"stakeAmount": 200, "selections": [sel(202, "home", 2.10), sel(203, "home", 2.10)]}, t1)
check("ali: losing double coupon", s == 200, (s, cl))
s, c2 = call("POST", "/api/coupons/global", {"stakeAmount": 100, "selections": [sel(204, "away", 3.25)]}, t2)
check("ayse: losing coupon (GS 2)", s == 200, (s, c2))
s, c1 = call("GET", "/api/credits/global", token=t1)
bal1 = c1.get("balance", c1.get("credits"))
check("credits deducted (300)", bal0 - bal1 == 300, (bal0, bal1))
s, again = call("POST", "/api/coupons/global", {"stakeAmount": 100, "selections": [sel(204, "draw", 3.40)]}, t1)
check("same match in another coupon allowed", s == 200, (s, again))
s, r = call("POST", "/api/coupons/global", {"stakeAmount": 100, "selections": [sel(201, "home", 2.10), sel(201, "away", 3.25)]}, t1)
check("same match twice in one coupon rejected", s == 400, (s, r))

print("== Settlement")
sql("UPDATE matches SET kickoff_at = now() - interval '3 hours' WHERE id IN (202,203,204)")
for ext in ("mock-003", "mock-004", "mock-005"):
    s, r = call("POST", f"/api/internal/matches/{ext}/finish", headers={"X-Internal-Key": KEY})
    check(f"finish {ext}", s == 200, (s, r))
time.sleep(2)
st = sql("SELECT status||':'||home_score||'-'||away_score FROM matches WHERE id=204")
check("match 204 finished 3-2", st == "FINISHED:3-2", st)
s, hist = call("GET", "/api/coupons/history", token=t1)
hist = hist if isinstance(hist, list) else (hist or {}).get("content", [])
by = {c["id"]: c for c in hist}
won = by.get(cw.get("id") if isinstance(cw, dict) else None)
lost = by.get(cl.get("id") if isinstance(cl, dict) else None)
check("winning coupon scored with points", won and won["status"] == "SCORED" and won["totalPoints"] > 0, won)
check("losing coupon scored with 0 points", lost and lost["status"] == "SCORED" and lost["totalPoints"] == 0, lost)
s, lb = call("GET", "/api/leaderboard", token=t1)
me = [e for e in lb if e["userId"] == u1] if s == 200 else []
check("leaderboard shows ali with points", me and me[0]["totalPoints"] > 0, (s, lb))
s, n = call("GET", "/api/notifications/unread-count", token=t1)
check("notifications endpoint", s == 200, (s, n))
s, c3 = call("GET", "/api/credits/global", token=t1)
check("credits after settlement readable", s == 200, (s, c3))

print("== Leagues & premium limits")
s, pl = call("POST", "/api/leagues/private/create", {"name": "Ofis", "leagueType": "PRIVATE"}, t1)
check("ali creates private league", s == 200 and pl.get("inviteCode"), (s, pl))
s, r = call("POST", "/api/leagues/private/join", {"inviteCode": pl.get("inviteCode")}, t2)
check("ayse joins with invite code", s == 200, (s, r))
s, r = call("POST", "/api/leagues/private/create", {"name": "Aile", "leagueType": "PRIVATE"}, t1)
check("2nd private league for free user -> PREMIUM_REQUIRED", s == 403 and (r or {}).get("code") == "PREMIUM_REQUIRED", (s, r))
s, mem = call("GET", f"/api/leagues/{pl['id']}/members", token=t1)
check("league members (2)", s == 200 and len(mem) == 2, (s, mem))
s, r = call("GET", f"/api/leagues/{pl['id']}", token=t3)
check("outsider cannot view private league", s in (403, 404), (s, r))
s, r = call("GET", f"/api/rankings/private/{pl['id']}", token=t3)
check("outsider cannot see private league ranking", s == 403, (s, r))
s, r = call("GET", f"/api/leaderboard?leagueId={pl['id']}")
check("private league ranking not public without login", s in (401, 403), (s, r))
s, pc = call("POST", f"/api/coupons/private/{pl['id']}", {"stakeAmount": 100, "selections": [sel(201, "home", 2.10)]}, t2)
check("coupon in private league", s == 200, (s, pc))
s, cr = call("GET", f"/api/credits/league/{pl['id']}", token=t2)
check("per-league credits", s == 200, (s, cr))
s, pub = call("POST", "/api/leagues", {"name": "Herkese Açık", "leagueType": "PUBLIC"}, t3)
check("cem creates public league", s == 200, (s, pub))
s, lst = call("GET", "/api/leagues/public", token=t1)
check("public league list", s == 200 and any(l["id"] == pub.get("id") for l in (lst if isinstance(lst, list) else [])), (s, str(lst)[:200]))
s, r = call("POST", f"/api/leagues/{pub['id']}/join", token=t1)
check("ali joins public league", s == 200, (s, r))
s, ps = call("GET", "/api/premium/status", token=t1)
check("premium status (free)", s == 200 and ps["premium"] is False and ps.get("accountToken"), (s, ps))
s, pr = call("GET", "/api/premium/products", token=t1)
check("premium products", s == 200, (s, pr))
s, r = call("POST", "/api/premium/apple/verify", {"transactionId": "123"}, t1)
check("apple verify without config fails cleanly (no 500)", s != 500 and s >= 400, (s, r))

print("== Friends, badge, head-to-head")
s, prof2 = call("GET", "/api/profile/me", token=t2)
s, r = call("POST", "/api/friends/requests", {"publicUserCode": prof2["publicUserCode"]}, t1)
check("friend request by code", s == 200, (s, r))
s, inc = call("GET", "/api/friends/requests/incoming", token=t2)
check("incoming request", s == 200 and len(inc) == 1, (s, inc))
s, r = call("POST", f"/api/friends/requests/{inc[0]['id']}/accept", token=t2)
check("accept request", s == 200, (s, r))
s, fl = call("GET", "/api/friends", token=t1)
check("friends list", s == 200 and len(fl) == 1, (s, fl))
s, r = call("GET", f"/api/friends/{u2}/head-to-head", token=t1)
check("head-to-head requires premium", s == 403 and (r or {}).get("code") == "PREMIUM_REQUIRED", (s, r))
sql(f"INSERT INTO subscriptions (user_id, platform, store_id, product_id, status, auto_renew, in_trial, started_at, expires_at, last_verified_at, created_at, updated_at) VALUES ({u1}, 'APPLE', 'e2e-1', 'premium.yearly', 'ACTIVE', true, false, now(), now() + interval '30 days', now(), now(), now())")
s, h2h = call("GET", f"/api/friends/{u2}/head-to-head", token=t1)
check("head-to-head as premium (1 common match)", s == 200 and h2h["commonMatches"] == 1 and h2h["meAhead"] == 1, (s, h2h))
s, r = call("POST", "/api/leagues/private/create", {"name": "Aile", "leagueType": "PRIVATE"}, t1)
check("premium user creates 2nd private league", s == 200, (s, r))
s, lb = call("GET", "/api/leaderboard", token=t2)
check("premium badge in leaderboard", any(e["userId"] == u1 and e.get("premium") for e in lb), lb)
rel = {e["userId"]: e.get("relation") for e in lb}
check("leaderboard rows carry the viewer's relation", rel.get(u2) == "SELF" and rel.get(u1) == "FRIEND" and rel.get(u3) == "NONE", rel)
s, fc = call("GET", f"/api/friends/{u2}/coupons", token=t1)
ids = [c["id"] for c in fc] if s == 200 else []
check("premium sees friend's global + shared-league coupons", s == 200 and c2["id"] in ids and pc["id"] in ids, (s, ids))
s, _ = call("PATCH", "/api/profile/share-coupons", {"shareCoupons": False}, t2)
s2, r = call("GET", f"/api/friends/{u2}/coupons", token=t1)
check("friend hides coupons -> COUPONS_HIDDEN", s == 200 and s2 == 403 and (r or {}).get("code") == "COUPONS_HIDDEN", (s, s2, r))
call("PATCH", "/api/profile/share-coupons", {"shareCoupons": True}, t2)
s, r = call("GET", f"/api/friends/{u2}/coupons", token=t3)
check("non-premium non-friend cannot see coupons", s == 403, (s, r))
s, r = call("GET", f"/api/friends/{u3}/head-to-head", token=t1)
check("head-to-head with non-friend refused", s == 403 and (r or {}).get("code") == "NOT_FRIENDS", (s, r))

print("== Push devices & settings")
s, _ = call("POST", "/api/devices", {"token": "e2e-fcm-token-1", "platform": "ios"}, t2)
check("register push token", s == 204, s)
check("push token stored", sql(f"SELECT count(*) FROM device_tokens WHERE user_id={u2}") == "1")
s, _ = call("POST", "/api/devices", {"token": "e2e-fcm-token-1", "platform": "WINDOWS"}, t2)
check("unknown platform rejected", s == 400, s)
s, st = call("GET", "/api/profile/notification-settings", token=t2)
check("notification settings default on", s == 200 and all(st.values()), (s, st))
s, st = call("PUT", "/api/profile/notification-settings", {"coupons": False, "credits": True, "friends": True, "leagues": False}, t2)
check("notification settings updated", s == 200 and st["coupons"] is False and st["leagues"] is False, (s, st))
s, _ = call("POST", "/api/devices/unregister", {"token": "e2e-fcm-token-1"}, t2)
check("unregister push token", s == 204 and sql(f"SELECT count(*) FROM device_tokens WHERE user_id={u2}") == "0", s)

print("== Password reset")
s, _ = call("POST", "/api/auth/password/forgot", {"email": "AYSE@e2e.dev"})
check("forgot (any case) -> 204", s == 204, s)
s, _ = call("POST", "/api/auth/password/forgot", {"email": "nobody@e2e.dev"})
check("forgot unknown -> 204 (no enumeration)", s == 204, s)
check("reset code stored hashed", sql(f"SELECT count(*) FROM password_reset_codes WHERE user_id={u2} AND code_hash LIKE '$2%'") == "1")
s, r = call("POST", "/api/auth/password/reset", {"email": "ayse@e2e.dev", "code": "000000", "newPassword": "newpass1"})
check("wrong reset code -> 400 INVALID_RESET_CODE", s == 400 and (r or {}).get("code") == "INVALID_RESET_CODE", (s, r))

print("== Account deletion")
s, r = call("POST", "/api/account/delete", {"password": "nope"}, t1)
check("delete with wrong password -> 403", s == 403, (s, r))
s, _ = call("POST", "/api/account/delete", {"password": "secret123"}, t1)
check("ali deletes account", s == 204, s)
owner = sql(f"SELECT owner_id FROM leagues WHERE id={pl['id']}")
check("private league ownership moved to ayse", owner == str(u2), owner)
s, r = call("POST", "/api/auth/login", {"email": "ali@e2e.dev", "password": "secret123"})
check("deleted user cannot log in", s == 401, (s, r))
s, r = call("GET", "/api/auth/me", token=t1)
check("old token of deleted user rejected", s in (401, 403), (s, r))
s, lb = call("GET", "/api/leaderboard", token=t2)
check("deleted user anonymised in leaderboard", any(e["userId"] == u1 and e["username"].startswith("Silinmiş") for e in lb), lb)
s, r = call("POST", "/api/auth/register", {"username": "ali", "email": "ali@e2e.dev", "password": "secret123", "ageConfirmed": True})
check("e-mail and username free again", s == 200, (s, r))

print("== Security")
s, _ = call("POST", "/api/internal/results/sync")
check("internal endpoint without key -> 403", s == 403, s)
s, _ = call("GET", "/actuator/metrics")
check("metrics without key -> 403", s == 403, s)
s, r = call("GET", "/actuator/health")
check("health public, no details", s == 200 and "components" not in (r or {}), r)
s, _ = call("GET", "/h2-console")
check("h2 console not reachable", s in (401, 403, 404), s)
codes = [call("POST", "/api/auth/login", {"email": "x@e2e.dev", "password": "y"})[0] for _ in range(12)]
check("login rate limited (429)", 429 in codes, codes)

print(f"\n{len(PASS)} passed, {len(FAIL)} failed")
for f in FAIL: print("  FAILED:", f)
sys.exit(1 if FAIL else 0)
