import { defineCollection, reference } from 'astro:content';
import { glob } from 'astro/loaders';
import { z } from 'astro/zod';
import { MAX_TITLE_LENGTH } from './lib/site';

const MAX_DESCRIPTION_LENGTH = 155;

const practiceAreas = defineCollection({
  loader: glob({ pattern: '*.md', base: './src/content/practice-areas' }),
  schema: z.object({
    title: z.string(),
    summary: z.string(),
    description: z.string().max(MAX_DESCRIPTION_LENGTH),
    order: z.number(),
  }),
});

const articles = defineCollection({
  loader: glob({ pattern: '*.md', base: './src/content/articles' }),
  schema: z.object({
    title: z.string().max(MAX_TITLE_LENGTH),
    description: z.string().max(MAX_DESCRIPTION_LENGTH),
    publishedAt: z.coerce.date(),
    updatedAt: z.coerce.date().optional(),
    practiceArea: reference('practiceAreas'),
  }),
});

export const collections = { practiceAreas, articles };
