#!/usr/bin/env bash
# Checks against the running application (dev profile on :8080) and its log files.
set -u
FAILED=0
pass() { echo "PASS  $1"; }
fail() { echo "FAIL  $1"; FAILED=1; }
check() { if eval "$2"; then pass "$1"; else fail "$1"; fi; }

BASE=http://localhost:8080
LOG=logs/movie-collection-manager.log
ERR=logs/movie-collection-manager-error.log

echo "== Swagger / OpenAPI =="
check "Swagger UI page loads"            '[ "$(curl -s -o /dev/null -w "%{http_code}" -L $BASE/swagger-ui.html)" = 200 ]'
check "OpenAPI has basicAuth scheme"     'curl -s $BASE/v3/api-docs | grep -q "\"basicAuth\""'
check "OpenAPI has Accept-Language field" 'curl -s $BASE/v3/api-docs | grep -q "Accept-Language"'

echo "== Localization =="
check "Status in Georgian by default"    'curl -s $BASE/api/status | grep -q "\"language\":\"ka\""'
check "Status in English with header"    'curl -s -H "Accept-Language: en" $BASE/api/status | grep -q "service is running"'
check "Status in English with ?lang=en"  'curl -s "$BASE/api/status?lang=en" | grep -q "\"language\":\"en\""'
check "Unsupported language -> Georgian" 'curl -s -H "Accept-Language: fr" $BASE/api/status | grep -q "\"language\":\"ka\""'
check "404 detail in Georgian"           'curl -s $BASE/api/movies/987654 | grep -q "ვერ მოიძებნა"'
check "Validation message in Georgian"   'curl -s -u admin:admin123 -X POST $BASE/api/genres -H "Content-Type: application/json" -d "{}" | grep -q "ჟანრის სახელი სავალდებულოა"'
check "401 title in English"             'curl -s -H "Accept-Language: en" -X POST $BASE/api/genres | grep -q "\"title\":\"Unauthorized\""'
check "Logout message in Georgian"       'curl -s -X POST $BASE/logout | grep -q "გამოხვედით"'

echo "== Logging =="
# A failed login with a recognizable password that must never reach the log
curl -s -o /dev/null -u admin:Sm0ke-Wr0ng-Pass -X POST $BASE/api/genres
sleep 1
check "Main log file exists"             '[ -s $LOG ]'
check "Error log file exists"            '[ -f $ERR ]'
check "Rolling archive folder configured" 'grep -q "archive" src/main/resources/logback-spring.xml'
check "CRUD create logged"               'grep -q "Director created" $LOG'
check "CRUD update logged"               'grep -q "Director updated" $LOG'
check "CRUD delete logged"               'grep -q "Director deleted" $LOG'
check "Genre delete logged"              'grep -q "Genre deleted" $LOG'
check "Poster upload logged"             'grep -q "Poster uploaded" $LOG'
check "Registration logged"              'grep -q "User registered" $LOG'
check "Failed login logged"              'grep -q "Authentication failed for user .admin." $LOG'
check "401 logged"                       'grep -q -- "-> 401" $LOG'
check "404 logged as WARN"               'grep -E -q "WARN .*-> 404" $LOG'
check "User shown in log lines"          'grep -q "\[user:admin\]" $LOG'
check "Request id shown in log lines"    'grep -E -q "\[req:[A-Za-z0-9-]{8,}\]" $LOG'
check "dev profile: DEBUG lines present" 'grep -q " DEBUG " $LOG'
check "dev profile: SQL logged"          'grep -q "org.hibernate.SQL" $LOG'
check "No admin password in logs"        '! grep -rq "admin123" logs/'
check "No user password in logs"         '! grep -rq "user123" logs/'
check "No wrong password in logs"        '! grep -rq -e "Sm0ke-Wr0ng-Pass" -e "wrong-password" logs/'
check "No registration password in logs" '! grep -rq "secret123" logs/'
check "No Authorization header in logs"  '! grep -rqi "Basic [A-Za-z0-9+/=]\{8,\}" logs/'
check "Error log has only ERROR lines"   '! grep -E "^[0-9]{4}-[0-9]{2}-[0-9]{2} " $ERR | grep -v " ERROR " | grep -q .'

exit $FAILED
