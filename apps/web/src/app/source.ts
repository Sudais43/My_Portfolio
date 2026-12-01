import { createMDXSource } from "@fumadocs/content-collections";
import {
  allBlogMetas,
  allBlogs,
  allProjectMetas,
  allProjects,
} from "content-collections";
import { loader } from "fumadocs-core/source";

function parseContentDate<T extends { date: string }>(document: T) {
  return { ...document, date: new Date(document.date) };
}

export const project = loader({
  baseUrl: "/projects",
  source: createMDXSource(allProjects.map(parseContentDate), allProjectMetas),
});

export const blog = loader({
  baseUrl: "/blog",
  source: createMDXSource(allBlogs.map(parseContentDate), allBlogMetas),
});
