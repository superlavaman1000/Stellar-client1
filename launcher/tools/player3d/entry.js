// Bundled by `npm run build:3d` into src/renderer/vendor/player3d.bundle.js (committed, so running the
// launcher needs no build step). Exposes skinview3d and the few three.js classes the 3D player uses.
import * as skinview3d from 'skinview3d';
import {
  BufferAttribute,
  BufferGeometry,
  CanvasTexture,
  DoubleSide,
  Group,
  Matrix4,
  Mesh,
  MeshBasicMaterial,
  MeshStandardMaterial,
  NearestFilter,
  Quaternion,
  SRGBColorSpace,
  Vector3,
} from 'three';

window.SV3D = {
  skinview3d,
  THREE: { BufferAttribute, BufferGeometry, CanvasTexture, DoubleSide, Group, Matrix4, Mesh, MeshBasicMaterial, MeshStandardMaterial, NearestFilter, Quaternion, SRGBColorSpace, Vector3 },
};
