---- MODULE FeeUpiUtrProtocol ----
\* Formal model of the Waqar Computer Institute ERP UPI/UTR fee protocol.
\* Grounded in the real Firestore rules: a UTR is claimed exactly once via the
\* atomic `used_utr_locks/{utr_number}` registry (firestore.rules:1093-1101);
\* the ledger only ever records VERIFIED payments and money is conserved.
\* ASSUMPTION: a used_utr_lock is never deleted while a payment references it
\* (admin deletion is an out-of-model privileged operation).
EXTENDS Naturals, FiniteSets

CONSTANTS Students, UTRs, Amounts

ASSUME Amounts \subseteq Nat
ASSUME Students /= {}

VARIABLES utrOwner, utrStatus, utrAmount, ledger, studentPaid, totalCollected

vars == <<utrOwner, utrStatus, utrAmount, ledger, studentPaid, totalCollected>>

UTRsResolved == \A u \in UTRs : utrStatus[u] \in {"VERIFIED", "REJECTED"}

\* Recursive summation over a function f restricted to a finite domain S.
RECURSIVE SumSet(_, _)
SumSet(f, S) ==
  IF S = {} THEN 0
  ELSE LET x == CHOOSE y \in S : TRUE
       IN f[x] + SumSet(f, S \ {x})

Init ==
  /\ utrOwner = [u \in UTRs |-> "NONE"]
  /\ utrStatus = [u \in UTRs |-> "UNUSED"]
  /\ utrAmount = [u \in UTRs |-> 0]
  /\ ledger = {}
  /\ studentPaid = [s \in Students |-> 0]
  /\ totalCollected = 0

\* Atomic claim-once: the UTR must be UNUSED before it can be verified and credited.
SubmitAndVerifyUtr(s, u, amt) ==
  /\ s \in Students
  /\ u \in UTRs
  /\ amt \in Amounts
  /\ utrStatus[u] = "UNUSED"
  /\ utrOwner[u] = "NONE"
  /\ utrOwner' = [utrOwner EXCEPT ![u] = s]
  /\ utrStatus' = [utrStatus EXCEPT ![u] = "VERIFIED"]
  /\ utrAmount' = [utrAmount EXCEPT ![u] = amt]
  /\ ledger' = ledger \union {[student |-> s, utr |-> u, amount |-> amt]}
  /\ studentPaid' = [studentPaid EXCEPT ![s] = @ + amt]
  /\ totalCollected' = totalCollected + amt

\* A duplicate attempt on an already-claimed UTR changes nothing; an invalid
\* submission on an UNUSED UTR only marks it REJECTED with zero credit.
RejectDuplicateOrInvalidUtr(s, u) ==
  /\ s \in Students
  /\ u \in UTRs
  /\ \/ utrStatus[u] = "VERIFIED"
       /\ UNCHANGED <<utrOwner, utrStatus, utrAmount, ledger, studentPaid, totalCollected>>
     \/ utrStatus[u] = "UNUSED"
       /\ utrStatus' = [utrStatus EXCEPT ![u] = "REJECTED"]
       /\ UNCHANGED <<utrOwner, utrAmount, ledger, studentPaid, totalCollected>>

\* Explicit terminal stuttering step so TLC also proves deadlock-freedom.
StutterWhenDone ==
  /\ UTRsResolved
  /\ UNCHANGED vars

Next ==
  \/ \E s \in Students, u \in UTRs, amt \in Amounts : SubmitAndVerifyUtr(s, u, amt)
  \/ \E s \in Students, u \in UTRs : RejectDuplicateOrInvalidUtr(s, u)
  \/ StutterWhenDone

Spec == Init /\ [][Next]_vars

\* ---------------------------------------------------------------------------
\* Safety invariants
\* ---------------------------------------------------------------------------

TypeOK ==
  /\ utrOwner \in [UTRs -> Students \union {"NONE"}]
  /\ utrStatus \in [UTRs -> {"UNUSED", "VERIFIED", "REJECTED"}]
  /\ utrAmount \in [UTRs -> Amounts \union {0}]
  /\ ledger \subseteq {[student |-> s, utr |-> u, amount |-> a] :
                        s \in Students, u \in UTRs, a \in Amounts}
  /\ studentPaid \in [Students -> Nat]
  /\ totalCollected \in Nat

\* One UTR can never back more than one ledger record (no double spend).
NoUtrDoubleSpend ==
  \A u \in UTRs : Cardinality({r \in ledger : r.utr = u}) <= 1

\* Only VERIFIED UTRs may appear in the ledger.
NoRejectedUtrInLedger ==
  \A r \in ledger : utrStatus[r.utr] = "VERIFIED"

\* Sum of student balances = total collected = sum of verified UTR amounts.
ConservationOfMoney ==
  LET credits == [u \in UTRs |->
                    IF utrStatus[u] = "VERIFIED" THEN utrAmount[u] ELSE 0]
  IN /\ SumSet(studentPaid, Students) = totalCollected
     /\ totalCollected = SumSet(credits, UTRs)

NonNegativeLedger ==
  /\ \A s \in Students : studentPaid[s] >= 0
  /\ totalCollected >= 0

\* The ledger itself (not just the UTR status) must account for every paisa:
\* total ledger amount = total collected, and each student's ledger slice matches
\* their credited balance. Catches a record written with the wrong amount/student.
LedgerMatchesBalances ==
  /\ SumSet([r \in ledger |-> r.amount], ledger) = totalCollected
  /\ \A s \in Students :
       SumSet([r \in ledger |-> IF r.student = s THEN r.amount ELSE 0], ledger)
         = studentPaid[s]

====
