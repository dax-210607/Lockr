@echo off
echo Running LOCKR Full System Verification Tests...
java -cp "out/production/LOCKR;lib/mysql-connector-j-26.10.0.jar" TestSystem
pause

