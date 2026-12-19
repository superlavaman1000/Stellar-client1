package com.stellarclient.practice.dojo;

/**
 * The two Orbit courses, matching the blocks in the map. RACE: Nova Circuit's start and its eight gate
 * centres {x,y,z,yaw}. JUMP: Starfall's start and its 36 jumps; every sixth is a checkpoint landing.
 * If the course blocks move, update these, the fall limits and the checks in OrbitTrial together.
 */
final class OrbitRoutes {
 private OrbitRoutes(){}
 static final int[][] RACE={{73,65,16,-178},{83,65,-63,-151},{148,65,-61,-100},{208,65,-74,-34},{172,65,-12,57},{180,65,35,-53},{197,65,97,60},{131,65,70,120},{74,65,57,161}};
 static final int[][] JUMP={{-14,66,48,0},{-14,67,51,0},{-13,67,54,0},{-14,68,57,0},{-14,68,61,0},{-13,69,64,0},{-13,69,68,0},{-13,70,71,0},{-14,70,74,0},{-13,71,77,0},{-13,71,81,0},{-14,72,84,0},{-14,72,88,0},{-14,73,91,0},{-13,73,94,0},{-14,74,97,0},{-14,74,101,0},{-13,75,104,0},{-13,75,108,0},{-13,76,111,0},{-14,76,114,0},{-13,77,117,0},{-13,77,121,0},{-14,78,124,0},{-14,78,128,0},{-14,79,131,0},{-13,79,134,0},{-14,80,137,0},{-14,80,141,0},{-13,81,144,0},{-13,81,148,0},{-13,82,151,0},{-14,82,154,0},{-13,83,157,0},{-13,83,161,0},{-14,84,164,0},{-14,84,168,0}};
 /** The ice track's centre line (the spline the map was carved along), for the game test's lap. */
 static final int[][] TRACK={{73,16},{73,-23},{83,-63},{111,-78},{148,-61},{180,-88},{208,-74},{211,-41},{172,-12},{155,10},{180,35},{210,65},{197,97},{153,98},{131,70},{99,73},{74,57}};
}
