-- SQL*Plus does not stop when a package or trigger compiles with errors,
-- so this check fails the run if anything is invalid.
DECLARE
    v_errors PLS_INTEGER;
BEGIN
    SELECT COUNT(*) INTO v_errors FROM user_errors;
    IF v_errors > 0 THEN
        FOR e IN (SELECT name, type, line, position, text
                    FROM user_errors
                   ORDER BY name, sequence) LOOP
            DBMS_OUTPUT.PUT_LINE(e.type || ' ' || e.name || ' line ' || e.line || ':' || e.position
                                 || '  ' || e.text);
        END LOOP;
        RAISE_APPLICATION_ERROR(-20900, v_errors || ' compilation error(s), see above');
    END IF;
    DBMS_OUTPUT.PUT_LINE('Compile check: all objects valid');
END;
/
