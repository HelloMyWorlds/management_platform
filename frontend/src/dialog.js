/** Safari 尚不支持 dialog.closedBy 时，用按下并松开都在对话框外才关闭。 */
export function attachLightDismiss(dialog) {
  if (!dialog || 'closedBy' in HTMLDialogElement.prototype || dialog.dataset.lightDismiss) return
  dialog.dataset.lightDismiss = 'true'
  let pressedOutside = false
  const outside = (event) => {
    const rect = dialog.getBoundingClientRect()
    return event.clientX < rect.left || event.clientX > rect.right || event.clientY < rect.top || event.clientY > rect.bottom
  }
  dialog.addEventListener('pointerdown', (event) => {
    pressedOutside = outside(event)
  })
  dialog.addEventListener('pointerup', (event) => {
    if (pressedOutside && outside(event)) dialog.close()
  })
}
