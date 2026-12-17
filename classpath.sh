LIB="$(pwd)/libraries"
CP="$(find -L "$LIB"/net/neoforged/neoforge -name '*.jar' | paste -sd:):$(find -L "$LIB"/net/minecraft/server -name '*-srg.jar'|head -1):$(pwd)/mixinextras.jar:$(find -L "$LIB" -name '*.jar' | paste -sd:)"
export CP
