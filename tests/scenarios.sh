set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WORK="$(mktemp -d)"

trap 'rm -rf "$WORK"' EXIT

cd "$ROOT"

mkdir -p out
javac --release 17 -Xlint:all -d out $(find src tests -name "*.java")

cd "$WORK"

passed=0

check() {
    if grep -Fq -- "$2" "$1"; then
        passed=$((passed + 1))
        printf 'PASS: %s\n' "$3"
    else
        printf 'FAILED: %s\n' "$3"
        cat "$1"
        exit 1
    fi
}

printf '%s\n' \
$'SHELFWISE\t1' \
$'BUDGET\t100.00' \
$'BOOK\t001\tEffective Java\tJoshua Bloch\tPROGRAMMING\t20.00\t2' \
$'BOOK\t002\tClean Code\tRobert C. Martin\tPROGRAMMING\t10.00\t0' \
$'REQUEST\tBORROW\tR1\tAli\t2026-12-15T10:00:00\t001' \
$'REQUEST\tREADING_PACK\tR2\tNigar\t2026-12-15T10:00:01\t001\t002' \
$'REQUEST\tRETURN\tR3\tMurad\t2026-12-15T10:00:02\t002\t4' \
$'REQUEST\tRESERVATION\tR4\tLeyla\t2026-12-15T10:00:03\t002' \
'END' > fixture.txt

printf 'INVALID SAVE FILE\n' > broken.txt

printf '1\n2\n2\n2\n2\n3\n4\n1\n2\n4\n1\n999\n4\n1\n-1\n6\n5\nabc\n99\n7\nsaved.txt\n8\nmissing.txt\n8\nbroken.txt\n3\n0\n' |
    timeout 20s java -cp "$ROOT/out" shelfwise.Main fixture.txt \
    > scenario.out 2>&1

check scenario.out '[OK] State loaded from fixture.txt' \
    'Command-line startup loading'

check scenario.out 'SHELFWISE CITY LIBRARY' \
    'Main menu displayed'

check scenario.out 'Pending: 4 | Budget: $100.00' \
    'Initial saved state restored'

check scenario.out '1. R1 | BORROW' \
    'First pending request'

check scenario.out '2. R2 | READING_PACK' \
    'Second pending request'

check scenario.out '3. R3 | RETURN' \
    'Third pending request'

check scenario.out '4. R4 | RESERVATION' \
    'Fourth pending request'

check scenario.out '[OK] R1 handled by Borrow Desk' \
    'Borrow processed successfully'

check scenario.out 'Budget: $102.00' \
    'Borrow fee added'

check scenario.out '[ERROR] Not enough copies for R2' \
    'Reading pack rejected'

check scenario.out '[OK] R3 handled by Return Desk' \
    'Return processed successfully'

check scenario.out 'Budget: $104.00' \
    'Late return fine added'

check scenario.out '[OK] R4 handled by Reservation Desk' \
    'Reservation processed successfully'

check scenario.out 'Budget: $107.00' \
    'Reservation fee added'

check scenario.out 'INVENTORY' \
    'Inventory displayed'

check scenario.out '[OK] Ordered 2 copies of "Clean Code" for $20.00' \
    'Restock succeeds'

check scenario.out 'Remaining budget: $87.00' \
    'Restock deducts correct amount'

check scenario.out '[ERROR] Not enough budget to order copies' \
    'Insufficient budget handled'

check scenario.out '[ERROR] Quantity must be positive' \
    'Negative quantity rejected'

check scenario.out 'LIBRARY STATISTICS' \
    'Statistics displayed'

check scenario.out 'Successful requests: 3' \
    'Successful request statistics'

check scenario.out 'Failed requests: 1' \
    'Failed request statistics'

check scenario.out 'Total income: $7.00' \
    'Total income statistics'

check scenario.out 'Current budget: $87.00' \
    'Current budget statistics'

check scenario.out 'ACTIVITY LOG' \
    'Activity log displayed'

check scenario.out '[ERROR] Please enter a valid integer' \
    'Invalid text input handled'

check scenario.out '[ERROR] Please choose a valid menu option' \
    'Invalid menu option handled'

check scenario.out '[OK] State saved to saved.txt' \
    'Menu save operation'

check saved.txt $'BUDGET\t87.00' \
    'Correct budget saved'

check saved.txt $'BOOK\t001\tEffective Java\tJoshua Bloch\tPROGRAMMING\t20.00\t1' \
    'Effective Java inventory saved correctly'

check saved.txt $'BOOK\t002\tClean Code\tRobert C. Martin\tPROGRAMMING\t10.00\t2' \
    'Clean Code inventory saved correctly'

check scenario.out '[ERROR] missing.txt' \
    'Missing save file handled'

check scenario.out '[ERROR] Invalid save file header' \
    'Corrupted save file handled'

check scenario.out 'Library budget: $87.00' \
    'Correct budget after load errors'

check scenario.out 'Closing ShelfWise. Goodbye!' \
    'Clean console exit'

check activity.log '[INFO] Request generator stopped' \
    'Background thread stopped'

printf '3\n6\n0\n' |
    timeout 20s java -cp "$ROOT/out" shelfwise.Main saved.txt \
    > restored.out 2>&1

check restored.out '[OK] State loaded from saved.txt' \
    'Saved state loads in new execution'

check restored.out 'Library budget: $87.00' \
    'Budget survives application restart'

check restored.out 'Successful requests: 3' \
    'Successful history survives restart'

check restored.out 'Failed requests: 1' \
    'Failed history survives restart'

printf '8\nfixture.txt\n1\n2\n0\n' |
    timeout 20s java -cp "$ROOT/out" shelfwise.Main \
    > menu-load.out 2>&1

check menu-load.out '[OK] State loaded from fixture.txt' \
    'Menu load operation'

check menu-load.out '1. R1 | BORROW' \
    'Menu load restores FIFO queue'

check menu-load.out '[OK] R1 handled by Borrow Desk' \
    'Processing resumes after menu load'

printf '3\n0\n' |
    timeout 20s java -cp "$ROOT/out" shelfwise.Main missing.txt \
    > missing-startup.out 2>&1

check missing-startup.out '[ERROR] Could not load state:' \
    'Missing startup file handled'

check missing-startup.out 'Library budget: $500.00' \
    'Default state used after startup failure'

printf '3\n0\n' |
    timeout 20s java -cp "$ROOT/out" shelfwise.Main broken.txt \
    > corrupt-startup.out 2>&1

check corrupt-startup.out '[ERROR] Could not load state:' \
    'Corrupted startup file handled'

check corrupt-startup.out 'Library budget: $500.00' \
    'Default state preserved after corrupted startup'

printf '\nALL %d SCENARIO TESTS PASSED\n' "$passed"
