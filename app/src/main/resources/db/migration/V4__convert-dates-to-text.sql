-- Dates were stored as epoch milliseconds of the local time; rewrite them as 'yyyy-MM-dd HH:mm:ss' text.
UPDATE tbl_transactions
SET date = datetime(date / 1000, 'unixepoch', 'localtime')
WHERE typeof(date) = 'integer';

UPDATE tbl_transactions
SET original_due_date = datetime(original_due_date / 1000, 'unixepoch', 'localtime')
WHERE typeof(original_due_date) = 'integer';

UPDATE tbl_schedules
SET start_date = datetime(start_date / 1000, 'unixepoch', 'localtime')
WHERE typeof(start_date) = 'integer';

UPDATE tbl_schedules
SET end_date = datetime(end_date / 1000, 'unixepoch', 'localtime')
WHERE typeof(end_date) = 'integer';
