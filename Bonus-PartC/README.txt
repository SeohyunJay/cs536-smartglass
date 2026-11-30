Preliminary Part C analysis

From the repository root, with Python and matplotlib installed:
python Bonus-PartC/analyze_baseline.py --logs data/baseline-logs --out data/part-c-results

Raw files in data/baseline-logs are deliberately ignored by Git. Preserve them
separately; they may be requested for grading. The script produces CSV tables,
JSON metrics and PNG/PDF figures. It selects one completed automatic trial by
explicit start/completion boundaries and inventories all other supplied sessions.

This does not establish completion of the full Part C field-trial requirements.
No accuracy estimate is produced without human ground truth. The plots use
application-layer measurements, not full packet capture or optical latency.
