import type { ReactNode } from 'react'

// An open PC in the same angled view as the logo's cube. x runs right, y towards the viewer, z up.
type Point = [number, number, number]
const flat = ([x, y, z]: Point) => [(x - y) * 2.6, (x + y) * 1.5 - z * 3]
const Face = ({ at, fill }: { at: Point[]; fill: string }) =>
  <polygon points={at.map(p => flat(p).map(n => n.toFixed(1)).join()).join(' ')} fill={fill} />

type Shades = [top: string, left: string, right: string]
const Box = ({ at: [x, y, z], size: [w, d, h], shades: [top, left, right] }: { at: Point; size: Point; shades: Shades }) => (
  <>
    <Face fill={top} at={[[x, y, z + h], [x + w, y, z + h], [x + w, y + d, z + h], [x, y + d, z + h]]} />
    <Face fill={left} at={[[x, y + d, z], [x + w, y + d, z], [x + w, y + d, z + h], [x, y + d, z + h]]} />
    <Face fill={right} at={[[x + w, y, z], [x + w, y + d, z], [x + w, y + d, z + h], [x + w, y, z + h]]} />
  </>
)

/** `on` places a point of the fan's own plane into the drawing. */
function Fan({ on, r, ring, blade, hub }: { on(a: number, b: number): Point; r: number; ring: string; blade: string; hub: string }) {
  const point = (radius: number, angle: number) => on(Math.cos(angle) * r * radius, Math.sin(angle) * r * radius)
  const circle = (radius: number) => Array.from({ length: 36 }, (_, i) => point(radius, (i * Math.PI) / 18))
  return (
    <>
      <Face at={circle(1)} fill={ring} />
      {Array.from({ length: 7 }, (_, i) => {
        const a = (i * Math.PI * 2) / 7
        return <Face key={i} fill={blade} at={[point(0.25, a), point(0.9, a + 0.15), point(0.9, a + 0.62), point(0.25, a + 0.7)]} />
      })}
      <Face at={circle(0.28)} fill={hub} />
    </>
  )
}

function Label({ at, dx, dy, children }: { at: Point; dx: number; dy: number; children: ReactNode }) {
  const [x, y] = flat(at)
  const side = dx < 0 ? -1 : 1
  return (
    <>
      <path d={`M${x} ${y}L${x + dx} ${y + dy}h${side * 14}`} fill="none" stroke="#fff" strokeWidth="1.6" />
      <circle cx={x} cy={y} r="3.5" fill="#fff" />
      <text x={x + dx + side * 20} y={y + dy + 7} textAnchor={side < 0 ? 'end' : 'start'} fill="#fff">{children}</text>
    </>
  )
}

const ORANGE: Shades = ['#ff9a5c', '#f97316', '#c9540a']
const INDIGO: Shades = ['#9a9dff', '#6366f1', '#4a45d6']
const LIGHT: Shades = ['#fbf9f4', '#dcd9d1', '#bdb9af']

export function PcDrawing({ label }: { label: string }) {
  return (
    <svg className="pc" viewBox="-225 -345 525 645" role="img" aria-label={label}>
      <Face fill="#2b2393" at={[[-14, -8, -5], [116, -8, -5], [116, 66, -5], [-14, 66, -5]]} />
      <Box at={[0, 0, -4]} size={[100, 50, 4]} shades={['#ffffff', '#d9d7f7', '#b9b5ef']} />
      <Face fill="#6b62e0" at={[[0, 0, 0], [0, 50, 0], [0, 50, 104], [0, 0, 104]]} />
      <Face fill="#5a50d6" at={[[0, 0, 0], [100, 0, 0], [100, 0, 104], [0, 0, 104]]} />
      {[32, 59, 86].map(z => (
        <Fan key={z} on={(a, b) => [0.5, 26 + a, z + b]} r={12} ring="#2b2393" blade="#ff9a4d" hub="#fff" />
      ))}
      <Box at={[0, 0, 0]} size={[100, 50, 20]} shades={['#efeefe', '#cfccf6', '#aaa5e8']} />
      <Box at={[22, 44, 6]} size={[34, 6.4, 9]} shades={LIGHT} />
      <Box at={[20, 0, 26]} size={[70, 3, 72]} shades={['#2a2380', '#1f1a66', '#17134f']} />
      <Box at={[20, 3, 36]} size={[68, 27, 9]} shades={ORANGE} />
      {[36, 68].map(x => (
        <Fan key={x} on={(a, b) => [x + a, 16.5 + b, 45.2]} r={10} ring="#7a3206" blade="#ffd9bf" hub="#fff" />
      ))}
      <Box at={[36, 3, 60]} size={[25, 22, 27]} shades={LIGHT} />
      <Fan on={(a, b) => [48.5 + a, 25.2, 73.5 + b]} r={11} ring="#2b2393" blade="#b9b5ef" hub="#f97316" />
      <Box at={[64.5, 3, 60]} size={[2.6, 9, 30]} shades={INDIGO} />
      <Box at={[70, 3, 60]} size={[2.6, 9, 30]} shades={INDIGO} />
      <Face fill="#fff" at={[[0, 0, 104], [100, 0, 104], [100, 3, 104], [3, 3, 104], [3, 50, 104], [0, 50, 104]]} />
      <Label at={[48, 25, 87]} dx={-92} dy={-164}>CPU</Label>
      <Label at={[72, 8, 90]} dx={62} dy={-62}>RAM</Label>
      <Label at={[88, 20, 41]} dx={62} dy={14}>GPU</Label>
      <Label at={[40, 50, 10]} dx={-52} dy={56}>PSU</Label>
    </svg>
  )
}
