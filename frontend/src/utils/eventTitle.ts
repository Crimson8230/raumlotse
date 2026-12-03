import { z } from 'zod'

/** Public event title of a reservation (feature 022): one line of plain text, mandatory, at most 100 characters. */
export const EVENT_TITLE_MAX_LENGTH = 100

/** Visible next to every field that edits the title; the title is public, so it must not contain personal names. */
export const EVENT_TITLE_HINT = 'öffentlich, keine Personennamen'

export const eventTitleSchema = z
  .string()
  .trim()
  .min(1, 'Veranstaltung ist ein Pflichtfeld.')
  .max(EVENT_TITLE_MAX_LENGTH, `Die Veranstaltung darf höchstens ${EVENT_TITLE_MAX_LENGTH} Zeichen lang sein.`)
  .refine((value) => !/\p{Cc}/u.test(value), 'Die Veranstaltung darf keine Zeilenumbrüche enthalten.')
