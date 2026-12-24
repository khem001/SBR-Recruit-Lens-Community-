# Refresh and evidence generation
Reuse one approved JD index per dashboard refresh. Avoid rebuilding identical visible library and JD rows. Current evidence uses pipeline-v3 prefix internally, preserving older evidence rows and human review history. Old evidence is no longer counted as current; rerun from cached pages. No physical file deduplication or task queue redesign in this commit.
