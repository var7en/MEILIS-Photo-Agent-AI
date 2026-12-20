#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
export PATH="/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin:$PATH"
T=$(mktemp -d ../../work/hostchecks.XXXXXX)
javac -d "$T" Transfer.java Agent.java ModelGuide.java ChatPlanner.java Capabilities.java tests/{TransferCheck,AgentCheck,CapabilitiesCheck,ChatPlannerCheck,Check,DescriptionsCheck}.java
for name in TransferCheck AgentCheck CapabilitiesCheck ChatPlannerCheck Check DescriptionsCheck; do java -ea -cp "$T" ai.savi4.$name; done
