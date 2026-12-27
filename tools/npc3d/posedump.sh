set -e; cd /home/claude/squarestar-; mkdir -p /tmp/pd/out; javac -nowarn -d /tmp/pd/out -cp /root/.m2/repository/org/joml/joml/1.10.8/joml-1.10.8.jar src/main/java/cz/adrrex/squarestar/NpcPoses.java /tmp/pd/cz/adrrex/squarestar/PoseDump.java
java -cp /tmp/pd/out:/root/.m2/repository/org/joml/joml/1.10.8/joml-1.10.8.jar cz.adrrex.squarestar.PoseDump "$@"
