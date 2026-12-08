export const departments = [
  'Computer Engineering',
  'Information Technology',
  'Artificial Intelligence and Data Science',
  'Electronics and Telecommunication',
]

const now = new Date()
const currentAcademicStartYear = now.getFullYear() - (now.getMonth() < 5 ? 1 : 0)

export const recentAcademicYears = Array.from({ length: 3 }, (_, index) => {
  const startYear = currentAcademicStartYear - index
  return `${startYear}-${startYear + 1}`
})
