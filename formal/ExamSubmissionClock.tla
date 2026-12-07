---- MODULE ExamSubmissionClock ----
\* Formal model of the Waqar Computer Institute ERP exam lifecycle:
\* 24x7 IST scheduling window, authoritative face-biometric unlock, one-shot
\* submission, exact auto-grading and the 5-minute delayed result release
\* (`resultReleaseAtMs = submittedAtMs + 300000`, functions/index.js).
EXTENDS Naturals

CONSTANTS Students, ExamStart, ExamEnd, ResultDelay, MaxClock, MaxScore

\* Keep the configured instance meaningful: a valid window, a release time
\* TLC can actually reach, and a non-empty student set.
ASSUME Students /= {}
ASSUME ExamStart < ExamEnd
ASSUME ExamEnd + ResultDelay <= MaxClock
ASSUME MaxScore >= 0

VARIABLES clock, faceVerified, examState, submitTime, score, resultVisible

vars == <<clock, faceVerified, examState, submitTime, score, resultVisible>>

Init ==
  /\ clock = 0
  /\ faceVerified = [s \in Students |-> FALSE]
  /\ examState = [s \in Students |-> "NOT_STARTED"]
  /\ submitTime = [s \in Students |-> 0]
  /\ score = [s \in Students |-> 0]
  /\ resultVisible = [s \in Students |-> FALSE]

TickClock ==
  /\ clock < MaxClock
  /\ clock' = clock + 1
  /\ UNCHANGED <<faceVerified, examState, submitTime, score, resultVisible>>

VerifyFace(s) ==
  /\ s \in Students
  /\ faceVerified' = [faceVerified EXCEPT ![s] = TRUE]
  /\ UNCHANGED <<clock, examState, submitTime, score, resultVisible>>

StartExam(s) ==
  /\ s \in Students
  /\ clock >= ExamStart
  /\ clock < ExamEnd
  /\ faceVerified[s] = TRUE
  /\ examState[s] = "NOT_STARTED"
  /\ examState' = [examState EXCEPT ![s] = "IN_PROGRESS"]
  /\ UNCHANGED <<clock, faceVerified, submitTime, score, resultVisible>>

SubmitExam(s) ==
  /\ s \in Students
  /\ examState[s] = "IN_PROGRESS"
  /\ clock <= ExamEnd
  /\ examState' = [examState EXCEPT ![s] = "SUBMITTED"]
  /\ submitTime' = [submitTime EXCEPT ![s] = clock]
  /\ UNCHANGED <<clock, faceVerified, score, resultVisible>>

AutoGradeExam(s, sc) ==
  /\ s \in Students
  /\ sc \in 0..MaxScore
  /\ examState[s] = "SUBMITTED"
  /\ examState' = [examState EXCEPT ![s] = "GRADED"]
  /\ score' = [score EXCEPT ![s] = sc]
  /\ UNCHANGED <<clock, faceVerified, submitTime, resultVisible>>

ReleaseResult(s) ==
  /\ s \in Students
  /\ examState[s] = "GRADED"
  /\ clock >= submitTime[s] + ResultDelay
  /\ resultVisible' = [resultVisible EXCEPT ![s] = TRUE]
  /\ UNCHANGED <<clock, faceVerified, examState, submitTime, score>>

\* Explicit terminal stuttering step so TLC also proves deadlock-freedom.
StutterWhenDone ==
  /\ clock = MaxClock
  /\ UNCHANGED vars

Next ==
  \/ TickClock
  \/ \E s \in Students : VerifyFace(s)
  \/ \E s \in Students : StartExam(s)
  \/ \E s \in Students : SubmitExam(s)
  \/ \E s \in Students, sc \in 0..MaxScore : AutoGradeExam(s, sc)
  \/ \E s \in Students : ReleaseResult(s)
  \/ StutterWhenDone

Spec == Init /\ [][Next]_vars

\* ---------------------------------------------------------------------------
\* Safety invariants
\* ---------------------------------------------------------------------------

TypeOK ==
  /\ clock \in 0..MaxClock
  /\ faceVerified \in [Students -> BOOLEAN]
  /\ examState \in [Students -> {"NOT_STARTED", "IN_PROGRESS", "SUBMITTED", "GRADED"}]
  /\ submitTime \in [Students -> 0..MaxClock]
  /\ score \in [Students -> 0..MaxScore]
  /\ resultVisible \in [Students -> BOOLEAN]

\* No exam ever starts without a verified face after the window opens.
\* (The window's upper bound is enforced by StartExam's `clock < ExamEnd` guard.)
NoEarlyExamAccess ==
  \A s \in Students :
    examState[s] /= "NOT_STARTED" =>
      (faceVerified[s] = TRUE /\ clock >= ExamStart)

\* The 5-minute release delay can never be bypassed.
NoEarlyResultLeak ==
  \A s \in Students :
    resultVisible[s] = TRUE =>
      (examState[s] = "GRADED" /\ clock >= submitTime[s] + ResultDelay)

ScoreAlwaysInBounds ==
  \A s \in Students :
    /\ score[s] \in 0..MaxScore
    /\ examState[s] /= "GRADED" => score[s] = 0

\* Submission is one-shot and only possible inside the exam window.
SubmissionLockedBeforeEnd ==
  \A s \in Students :
    examState[s] \in {"SUBMITTED", "GRADED"} =>
      (submitTime[s] >= ExamStart /\ submitTime[s] <= ExamEnd)

====
