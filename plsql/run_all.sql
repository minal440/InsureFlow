-- Builds the InsureFlow Oracle layer from scratch and runs the tests.
-- Usage (from this folder):  sqlplus user/password@//host:1521/service @run_all.sql
-- Stops at the first error with a non-zero exit code, so CI fails visibly.

SET SERVEROUTPUT ON SIZE UNLIMITED
SET FEEDBACK OFF
SET ECHO OFF
SET DEFINE OFF
WHENEVER SQLERROR EXIT FAILURE ROLLBACK

PROMPT == Building schema ==
@@00_drop.sql
@@01_schema.sql
@@02_insureflow_pkg.sql
@@03_triggers.sql
@@tests/test_util.sql
@@04_check_compile.sql

PROMPT == Running tests ==
@@tests/test_insureflow.sql

ROLLBACK;
EXIT SUCCESS
